package com.dtached.dtached.config;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.service.EmailService;
import com.dtached.dtached.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class PlayerReminderJob {

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final PlatformSettingRepository settingRepository;
    private final EmailService emailService;
    private final NotificationService notificationService;

    @Scheduled(cron = "0 0 10 * * MON,THU") // 10 AM on Monday and Thursday
    public void sendReminders() {
        if (!mailEnabled) {
            log.info("Player reminders skipped (mail disabled)");
            return;
        }

        // Check feature flag
        boolean enabled = settingRepository.findById("feature.playerReminders")
                .map(s -> "true".equalsIgnoreCase(s.getSettingValue()))
                .orElse(false);

        if (!enabled) {
            log.info("Player reminders skipped (feature disabled)");
            return;
        }

        log.info("Sending player & coach reminders...");
        int playerCount = sendPlayerReminders();
        int coachCount = sendCoachReminders();
        log.info("Reminders sent: {} players, {} coaches", playerCount, coachCount);
    }

    int sendPlayerReminders() {
        List<Player> players = playerRepository.findAllWithUser();
        int sent = 0;

        for (Player player : players) {
            User user = player.getUser();
            if (user == null || user.getEmail() == null) continue;

            List<String> pendingItems = new ArrayList<>();
            Map<String, String> vars = new HashMap<>();
            vars.put("player_name", player.getFirstName() != null ? player.getFirstName() : "Player");

            // Check waiver
            if (!"SIGNED".equals(player.getWaiverStatus())) {
                pendingItems.add("Sign your medical waiver");
                vars.put("waiver_pending", "true");
            }

            // Check profile completeness
            List<String> missingFields = new ArrayList<>();
            if (player.getDob() == null || player.getDob().isBlank()) missingFields.add("date of birth");
            if (player.getPosition() == null || player.getPosition().isBlank()) missingFields.add("position");
            if (player.getJerseySize() == null || player.getJerseySize().isBlank()) missingFields.add("jersey size");
            if (player.getGender() == null || player.getGender().isBlank()) missingFields.add("gender");

            if (!missingFields.isEmpty()) {
                pendingItems.add("Complete profile: " + String.join(", ", missingFields));
                vars.put("profile_incomplete", "true");
                vars.put("missing_fields", String.join(", ", missingFields));
            }

            if (pendingItems.isEmpty()) continue;

            // Send email
            try {
                emailService.sendPlayerReminder(user.getEmail(), vars);
            } catch (Exception e) {
                log.warn("Failed to send reminder email to {}: {}", user.getEmail(), e.getMessage());
            }

            // Send in-app notification
            String message = String.join(". ", pendingItems) + ".";
            notificationService.send(user.getId(), "REMINDER",
                    "Action Required", message, "/dashboard");
            sent++;
        }
        return sent;
    }

    int sendCoachReminders() {
        List<User> coaches = userRepository.findByRole(UserRole.COACH);
        int sent = 0;

        for (User coach : coaches) {
            if (coach.getEmail() == null) continue;

            List<String> pendingItems = new ArrayList<>();
            Map<String, String> vars = new HashMap<>();
            vars.put("coach_name", coach.getFirstName() != null ? coach.getFirstName() : "Coach");

            // Check profile completeness
            List<String> missingFields = new ArrayList<>();
            if (coach.getFirstName() == null || coach.getFirstName().isBlank() || "Coach".equals(coach.getFirstName()))
                missingFields.add("first name");
            if (coach.getLastName() == null || coach.getLastName().isBlank())
                missingFields.add("last name");
            if (coach.getPhotoUrl() == null || coach.getPhotoUrl().isBlank())
                missingFields.add("profile photo");

            if (!missingFields.isEmpty()) {
                pendingItems.add("Complete profile: " + String.join(", ", missingFields));
                vars.put("profile_incomplete", "true");
                vars.put("missing_fields", String.join(", ", missingFields));
            }

            // Check event registration
            List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(coach.getId());
            boolean hasAnyRegistration = false;
            boolean hasTeamSetupIssue = false;
            StringBuilder teamSetupMsg = new StringBuilder();

            for (TeamStaff staff : staffEntries) {
                Team team = staff.getTeam();
                if (team == null) continue;

                // Check event registration
                List<EventRegistration> regs = eventRegistrationRepository.findByTeamId(team.getId());
                if (!regs.isEmpty()) hasAnyRegistration = true;

                // Check team setup
                var divisions = teamDivisionRepository.findByTeamId(team.getId());
                var players = playerRepository.findByTeamId(team.getId());
                if (divisions.isEmpty()) {
                    hasTeamSetupIssue = true;
                    teamSetupMsg.append(team.getName()).append(" has no divisions set up. ");
                }
                if (players.isEmpty()) {
                    hasTeamSetupIssue = true;
                    teamSetupMsg.append(team.getName()).append(" has no players. ");
                }
            }

            if (!staffEntries.isEmpty() && !hasAnyRegistration) {
                pendingItems.add("Register your team for events");
                vars.put("no_event_registration", "true");
            }

            if (hasTeamSetupIssue) {
                pendingItems.add("Set up your team");
                vars.put("team_setup_needed", "true");
                vars.put("team_setup_message", teamSetupMsg.toString().trim());
            }

            if (pendingItems.isEmpty()) continue;

            // Send email
            try {
                emailService.sendCoachReminder(coach.getEmail(), vars);
            } catch (Exception e) {
                log.warn("Failed to send reminder email to {}: {}", coach.getEmail(), e.getMessage());
            }

            // Send in-app notification
            String message = String.join(". ", pendingItems) + ".";
            notificationService.send(coach.getId(), "REMINDER",
                    "Action Required — Your Team", message, "/dashboard");
            sent++;
        }
        return sent;
    }
}
