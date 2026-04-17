package com.dtached.service;

import com.dtached.model.*;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminEmailService {

    private final EmailService emailService;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final EventRepository eventRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final EmailLogRepository emailLogRepository;
    private final AuditService auditService;

    // ─── Preview ───

    public Map<String, Object> previewBulkEmail(String type) {
        List<Map<String, Object>> recipients = resolveRecipients(type);

        List<Map<String, Object>> preview = recipients.stream()
                .limit(20)
                .collect(Collectors.toList());

        return Map.of(
                "recipientCount", recipients.size(),
                "recipients", preview
        );
    }

    // ─── Bulk send ───

    public Map<String, Object> sendBulkEmail(String type, Long adminUserId) {
        String batchId = UUID.randomUUID().toString();
        List<Map<String, Object>> recipients = resolveRecipients(type);

        int successCount = 0;
        int failureCount = 0;
        List<String> failedEmails = new ArrayList<>();

        for (Map<String, Object> recipient : recipients) {
            String email = (String) recipient.get("email");
            String name = (String) recipient.get("name");
            Long userId = (Long) recipient.get("userId");

            boolean success = sendByType(type, email, name, recipient);

            emailLogRepository.save(EmailLog.builder()
                    .batchId(batchId)
                    .emailType(type)
                    .recipientEmail(email)
                    .recipientName(name)
                    .recipientUserId(userId)
                    .subject(subjectForType(type))
                    .status(success ? "SENT" : "FAILED")
                    .errorMessage(success ? null : "Send failed")
                    .sentBy(adminUserId)
                    .createdAt(LocalDateTime.now())
                    .build());

            if (success) {
                successCount++;
            } else {
                failureCount++;
                failedEmails.add(email);
            }
        }

        auditService.logAction("EMAIL", null, "BULK_SEND", adminUserId, null,
                "Bulk email [" + type + "] sent to " + recipients.size() + " recipients (batch " + batchId + ")");

        return Map.of(
                "batchId", batchId,
                "totalRecipients", recipients.size(),
                "successCount", successCount,
                "failureCount", failureCount,
                "failedEmails", failedEmails
        );
    }

    // ─── Custom email ───

    public Map<String, Object> sendCustomEmail(String subject, String body, String recipientGroup,
                                                List<Long> specificUserIds, Long adminUserId) {
        String batchId = UUID.randomUUID().toString();

        List<User> users = switch (recipientGroup) {
            case "all-players" -> {
                List<Player> players = playerRepository.findAll();
                yield players.stream()
                        .map(Player::getUser)
                        .filter(Objects::nonNull)
                        .distinct()
                        .collect(Collectors.toList());
            }
            case "all-coaches" -> {
                List<TeamStaff> coaches = teamStaffRepository.findByRole(TeamStaffRole.HEAD_COACH);
                yield coaches.stream()
                        .map(TeamStaff::getUser)
                        .filter(Objects::nonNull)
                        .distinct()
                        .collect(Collectors.toList());
            }
            case "specific" -> {
                if (specificUserIds == null || specificUserIds.isEmpty()) {
                    yield List.<User>of();
                }
                yield userRepository.findAllById(specificUserIds);
            }
            default -> throw new IllegalArgumentException("Unknown recipient group: " + recipientGroup);
        };

        int successCount = 0;
        int failureCount = 0;
        List<String> failedEmails = new ArrayList<>();

        for (User user : users) {
            String recipientName = buildUserName(user);
            boolean success = trySendCustomAdminEmail(user.getEmail(), recipientName, subject, body);

            emailLogRepository.save(EmailLog.builder()
                    .batchId(batchId)
                    .emailType("custom-" + recipientGroup)
                    .recipientEmail(user.getEmail())
                    .recipientName(recipientName)
                    .recipientUserId(user.getId())
                    .subject(subject)
                    .status(success ? "SENT" : "FAILED")
                    .errorMessage(success ? null : "Send failed")
                    .sentBy(adminUserId)
                    .createdAt(LocalDateTime.now())
                    .build());

            if (success) {
                successCount++;
            } else {
                failureCount++;
                failedEmails.add(user.getEmail());
            }
        }

        auditService.logAction("EMAIL", null, "CUSTOM_SEND", adminUserId, null,
                "Custom email [" + subject + "] sent to " + users.size() + " recipients (" + recipientGroup + ", batch " + batchId + ")");

        return Map.of(
                "batchId", batchId,
                "totalRecipients", users.size(),
                "successCount", successCount,
                "failureCount", failureCount,
                "failedEmails", failedEmails
        );
    }

    // ─── Individual email ───

    public Map<String, Object> sendIndividualEmail(Long userId, String subject, String body, Long adminUserId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));

        String batchId = UUID.randomUUID().toString();
        String recipientName = buildUserName(user);

        boolean success = trySendCustomAdminEmail(user.getEmail(), recipientName, subject, body);

        emailLogRepository.save(EmailLog.builder()
                .batchId(batchId)
                .emailType("individual")
                .recipientEmail(user.getEmail())
                .recipientName(recipientName)
                .recipientUserId(user.getId())
                .subject(subject)
                .status(success ? "SENT" : "FAILED")
                .errorMessage(success ? null : "Send failed")
                .sentBy(adminUserId)
                .createdAt(LocalDateTime.now())
                .build());

        auditService.logAction("EMAIL", userId, "INDIVIDUAL_SEND", adminUserId, null,
                "Individual email [" + subject + "] sent to " + user.getEmail());

        return Map.of(
                "batchId", batchId,
                "recipientEmail", user.getEmail(),
                "recipientName", recipientName,
                "status", success ? "SENT" : "FAILED"
        );
    }

    // ─── History ───

    public Page<EmailLog> getEmailHistory(int page, int size) {
        return emailLogRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(page, size));
    }

    // ─── Admin identity resolution ───

    /**
     * Resolves the authenticated admin's user ID from their email address.
     * Used by the controller to pass the admin ID into bulk/custom/individual email operations.
     */
    public Long resolveAdminId(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        return user.getId();
    }

    // ─── Private: resolve recipients by type ───

    private List<Map<String, Object>> resolveRecipients(String type) {
        return switch (type) {
            case "incomplete-profiles" -> buildIncompleteProfileRecipients();
            case "coaches-no-players" -> buildCoachesNoPlayersRecipients();
            case "free-agents" -> buildFreeAgentRecipients();
            case "event-deadline" -> buildEventDeadlineRecipients();
            case "payment-reminder" -> buildPaymentReminderRecipients();
            default -> throw new IllegalArgumentException("Unknown email type: " + type);
        };
    }

    private List<Map<String, Object>> buildIncompleteProfileRecipients() {
        return playerRepository.findPlayersWithIncompleteProfiles().stream()
                .filter(p -> p.getUser() != null)
                .map(p -> recipientMap(p.getUser().getId(), p.getUser().getEmail(), buildUserName(p.getUser())))
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> buildCoachesNoPlayersRecipients() {
        List<Team> teams = teamRepository.findApprovedTeamsWithNoPlayers();
        List<Map<String, Object>> recipients = new ArrayList<>();

        for (Team team : teams) {
            List<TeamStaff> staff = teamStaffRepository.findByTeamId(team.getId());
            staff.stream()
                    .filter(s -> s.getRole() == TeamStaffRole.HEAD_COACH)
                    .findFirst()
                    .ifPresent(coach -> {
                        User user = coach.getUser();
                        if (user != null) {
                            Map<String, Object> r = recipientMap(user.getId(), user.getEmail(), buildUserName(user));
                            r.put("teamName", team.getName());
                            recipients.add(r);
                        }
                    });
        }
        return recipients;
    }

    private List<Map<String, Object>> buildFreeAgentRecipients() {
        return playerRepository.findByStatus("FREE_AGENT").stream()
                .filter(p -> p.getUser() != null)
                .map(p -> recipientMap(p.getUser().getId(), p.getUser().getEmail(), buildUserName(p.getUser())))
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> buildEventDeadlineRecipients() {
        LocalDate now = LocalDate.now();
        LocalDate deadline = now.plusDays(7);
        List<TournamentEvent> events = eventRepository.findWithUpcomingDeadline(now, deadline);

        Set<Long> seenUserIds = new HashSet<>();
        List<Map<String, Object>> recipients = new ArrayList<>();

        for (TournamentEvent event : events) {
            List<EventRegistration> registrations = eventRegistrationRepository.findByEventId(event.getId());
            for (EventRegistration reg : registrations) {
                Team team = reg.getTeam();
                if (team == null) continue;

                List<TeamStaff> staff = teamStaffRepository.findByTeamId(team.getId());
                staff.stream()
                        .filter(s -> s.getRole() == TeamStaffRole.HEAD_COACH)
                        .findFirst()
                        .ifPresent(coach -> {
                            User user = coach.getUser();
                            if (user != null && seenUserIds.add(user.getId())) {
                                Map<String, Object> r = recipientMap(user.getId(), user.getEmail(), buildUserName(user));
                                r.put("eventName", event.getName());
                                r.put("deadline", event.getRegistrationDeadline() != null
                                        ? event.getRegistrationDeadline().toString() : "soon");
                                recipients.add(r);
                            }
                        });
            }
        }
        return recipients;
    }

    private List<Map<String, Object>> buildPaymentReminderRecipients() {
        return playerRepository.findAll().stream()
                .filter(p -> p.getIsVerified() == null || !p.getIsVerified())
                .filter(p -> p.getUser() != null)
                .map(p -> recipientMap(p.getUser().getId(), p.getUser().getEmail(), buildUserName(p.getUser())))
                .collect(Collectors.toList());
    }

    // ─── Private: send helpers ───

    private boolean sendByType(String type, String email, String name, Map<String, Object> recipient) {
        try {
            switch (type) {
                case "incomplete-profiles" -> emailService.sendIncompleteProfileReminder(email, name);
                case "coaches-no-players" -> {
                    String teamName = (String) recipient.getOrDefault("teamName", "your team");
                    emailService.sendCoachesNoPlayersReminder(email, name, teamName);
                }
                case "free-agents" -> emailService.sendFreeAgentReminder(email, name);
                case "event-deadline" -> {
                    String eventName = (String) recipient.getOrDefault("eventName", "the event");
                    String deadlineStr = (String) recipient.getOrDefault("deadline", "soon");
                    emailService.sendEventDeadlineReminder(email, name, eventName, deadlineStr);
                }
                case "payment-reminder" -> emailService.sendPaymentReminder(email, name);
                default -> { return false; }
            }
            return true;
        } catch (Exception e) {
            log.error("Failed to send {} email to {}: {}", type, email, e.getMessage());
            return false;
        }
    }

    private boolean trySendCustomAdminEmail(String to, String recipientName, String subject, String body) {
        try {
            emailService.sendCustomAdminEmail(to, recipientName, subject, body);
            return true;
        } catch (Exception e) {
            log.error("Failed to send custom email to {}: {}", to, e.getMessage());
            return false;
        }
    }

    private String subjectForType(String type) {
        return switch (type) {
            case "incomplete-profiles" -> "Complete Your Player Profile";
            case "coaches-no-players" -> "Your Team Needs Players";
            case "free-agents" -> "Join a Team on Dtached";
            case "event-deadline" -> "Event Registration Deadline Approaching";
            case "payment-reminder" -> "Player Card Payment Pending";
            default -> "Dtached Notification";
        };
    }

    private Map<String, Object> recipientMap(Long userId, String email, String name) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", userId);
        map.put("email", email);
        map.put("name", name);
        return map;
    }

    private String buildUserName(User user) {
        String first = user.getFirstName() != null ? user.getFirstName() : "";
        String last = user.getLastName() != null ? user.getLastName() : "";
        String full = (first + " " + last).trim();
        return full.isEmpty() ? "there" : full;
    }
}
