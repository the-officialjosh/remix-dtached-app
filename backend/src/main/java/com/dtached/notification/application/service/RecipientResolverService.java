package com.dtached.notification.application.service;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.domain.entity.*;
import com.dtached.event.infrastructure.repository.*;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Resolves the recipient list for a given bulk-email type or custom-email group.
 * Pure read service — owns all 6 entity-lookup repositories and has
 * no send/log side-effects.
 */
@Service
@RequiredArgsConstructor
public class RecipientResolverService {

    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final EventRepository eventRepository;
    private final EventRegistrationRepository eventRegistrationRepository;

    /**
     * Dispatches on {@code type} and returns the resolved recipient list.
     * Each map contains at minimum: {@code userId}, {@code email}, {@code name}.
     */
    public List<Map<String, Object>> resolve(String type) {
        return switch (type) {
            case "incomplete-profiles" -> buildIncompleteProfileRecipients();
            case "coaches-no-players"  -> buildCoachesNoPlayersRecipients();
            case "free-agents"         -> buildFreeAgentRecipients();
            case "event-deadline"      -> buildEventDeadlineRecipients();
            case "payment-reminder"    -> buildPaymentReminderRecipients();
            default -> throw new IllegalArgumentException("Unknown email type: " + type);
        };
    }

    /**
     * Resolves the list of {@link User} recipients for the custom-email endpoint.
     *
     * @param recipientGroup "all-players", "all-coaches", or "specific"
     * @param specificUserIds required when {@code recipientGroup} is "specific"
     */
    public List<User> resolveCustomRecipientUsers(String recipientGroup, List<Long> specificUserIds) {
        return switch (recipientGroup) {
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
    }

    /**
     * Looks up a single user by ID; throws {@link IllegalArgumentException} when absent.
     */
    public User resolveUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
    }

    /**
     * Looks up a user by email; throws {@link RuntimeException} when absent.
     */
    public User resolveUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
    }

    // ─── Builder methods ───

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

    // ─── Shared helpers ───

    private Map<String, Object> recipientMap(Long userId, String email, String name) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", userId);
        map.put("email", email);
        map.put("name", name);
        return map;
    }

    public static String buildUserName(User user) {
        String first = user.getFirstName() != null ? user.getFirstName() : "";
        String last  = user.getLastName()  != null ? user.getLastName()  : "";
        String full  = (first + " " + last).trim();
        return full.isEmpty() ? "there" : full;
    }
}
