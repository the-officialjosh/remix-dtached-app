package com.dtached.registration.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.*;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.domain.entity.EventRegistrationPlayer;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.domain.value.RegistrationView;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.EmailPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.player.domain.entity.Player;

/**
 * Team-side of {@link RegistrationService}. Owns:
 * <ul>
 *   <li>{@link EventRegistrationRepository} — the {@code event_registrations} table</li>
 *   <li>{@link EventRegistrationPlayerRepository} — the coach-assigned roster join table</li>
 * </ul>
 *
 * <p>Event-domain reads (Event, EventDivision, EventPackage) are routed through
 * {@link RegistrationEventContextPort} so this class never holds direct references
 * to Event-side repositories.
 *
 * <p>Package-private: callers should go through {@link RegistrationService}, not here.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class TeamRegistrationHandler {

    private final RegistrationEventContextPort eventContextPort;
    private final EventRegistrationRepository registrationRepository;
    private final EventRegistrationPlayerRepository eventRegPlayerRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamAuthorizationHelper authHelper;
    private final EmailPort emailPort;
    private final AuditService auditService;

    // ========== register ==========

    RegistrationView.TeamView register(RegistrationIntent.TeamIntent intent, String actorEmail) {
        RegistrationEventContext ctx = eventContextPort.loadForRegistration(
                intent.eventId(), intent.divisionId(), intent.packageId());

        TournamentEvent event = ctx.event();

        // Package scope validation — must happen after the port resolves the package.
        if (ctx.selectedPackage() != null) {
            RegistrationEventGuards.validatePackageScope(
                    ctx.selectedPackage(), RegistrationEventGuards.SCOPE_TEAM, event.getId());
        }

        long currentCount = registrationRepository.countByEventId(event.getId());
        RegistrationEventGuards.validateOpenForRegistration(event, currentCount);

        Team team = requireManagedTeam(actorEmail, intent.teamId());
        assertNotAlreadyRegistered(event.getId(), team.getId());

        EventRegistration reg = EventRegistration.builder()
                .event(event)
                .division(ctx.division())
                .team(team)
                .selectedPackage(ctx.selectedPackage())
                .status(RegistrationStatusMachine.PENDING)
                .paymentStatus("UNPAID")
                .purchasedSlots(intent.purchasedSlots() != null ? intent.purchasedSlots() : 0)
                .notes(intent.notes())
                .build();

        syncRoster(reg, intent.assignedPlayerIds());

        EventRegistration saved = registrationRepository.save(reg);
        return RegistrationViewMapper.toTeamView(saved);
    }

    // ========== update ==========

    RegistrationView.TeamView update(Long registrationId,
                                     RegistrationIntent.TeamIntent intent,
                                     String actorEmail) {
        EventRegistration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalStateException("Registration not found"));

        // If the caller gives a different teamId than what's on record, the old service
        // silently ignored it. Be explicit and reject — caller should use cancel + register.
        if (intent.teamId() != null && !Objects.equals(intent.teamId(), reg.getTeam().getId())) {
            throw new IllegalArgumentException("Cannot change team on an existing registration");
        }

        requireManagedTeam(actorEmail, reg.getTeam().getId());

        // For updates, resolve only the fields the caller wants to change. We re-use
        // the port by passing the existing event id so the event itself is loaded
        // (needed for package scope validation), but we only apply division/package
        // if the intent provides them.
        if (intent.packageId() != null || intent.divisionId() != null) {
            RegistrationEventContext ctx = eventContextPort.loadForRegistration(
                    reg.getEvent().getId(), intent.divisionId(), intent.packageId());

            if (intent.packageId() != null) {
                RegistrationEventGuards.validatePackageScope(
                        ctx.selectedPackage(), RegistrationEventGuards.SCOPE_TEAM, ctx.event().getId());
                reg.setSelectedPackage(ctx.selectedPackage());
            }

            if (intent.divisionId() != null) {
                reg.setDivision(ctx.division());
            }
        }

        if (intent.notes() != null) {
            reg.setNotes(intent.notes());
        }

        syncRoster(reg, intent.assignedPlayerIds());

        EventRegistration saved = registrationRepository.save(reg);
        return RegistrationViewMapper.toTeamView(saved);
    }

    // ========== transition ==========

    RegistrationView.TeamView transition(Long registrationId, String newStatus, String actorEmail) {
        EventRegistration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalStateException("Registration not found"));

        requireAdmin(actorEmail);
        RegistrationStatusMachine.requireLegalTransition(reg.getStatus(), newStatus);
        reg.setStatus(newStatus);

        EventRegistration saved = registrationRepository.save(reg);
        notifyHeadCoachSafe(saved);
        return RegistrationViewMapper.toTeamView(saved);
    }

    // ========== cancel ==========

    void cancel(Long registrationId, String actorEmail) {
        EventRegistration reg = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new IllegalStateException("Registration not found"));

        // Cancellation is allowed by admin OR by a coach who manages the team.
        if (!isAdmin(actorEmail)) {
            requireManagedTeam(actorEmail, reg.getTeam().getId());
        }

        RegistrationStatusMachine.requireLegalTransition(
                reg.getStatus(), RegistrationStatusMachine.CANCELLED);
        reg.setStatus(RegistrationStatusMachine.CANCELLED);
        registrationRepository.save(reg);
    }

    // ========== read ==========

    Optional<RegistrationView.TeamView> find(Long registrationId) {
        return registrationRepository.findById(registrationId)
                .map(RegistrationViewMapper::toTeamView);
    }

    /**
     * Look up a single team registration by event + team in one indexed query.
     * The caller must own the team (or be an admin); auth is checked before the
     * repository is consulted.
     */
    Optional<RegistrationView.TeamView> findByEventAndTeam(Long eventId, Long teamId, String actorEmail) {
        if (!isAdmin(actorEmail)) {
            requireManagedTeam(actorEmail, teamId);
        }
        return registrationRepository.findByEventIdAndTeamId(eventId, teamId)
                .map(RegistrationViewMapper::toTeamView);
    }

    List<RegistrationView.TeamView> listForEvent(Long eventId) {
        return registrationRepository.findByEventId(eventId).stream()
                .map(RegistrationViewMapper::toTeamView)
                .toList();
    }

    List<RegistrationView.TeamView> listForUserAsManager(Long userId) {
        // Resolve every team the user staffs, then return registrations for those teams.
        List<TeamStaff> staffEntries = authHelper.getStaffEntries(userId);
        List<RegistrationView.TeamView> out = new ArrayList<>();
        for (TeamStaff s : staffEntries) {
            registrationRepository.findByTeamId(s.getTeam().getId())
                    .forEach(r -> out.add(RegistrationViewMapper.toTeamView(r)));
        }
        return out;
    }

    List<RegistrationView.TeamView> listForTeam(Long teamId, String actorEmail) {
        if (!isAdmin(actorEmail)) {
            requireManagedTeam(actorEmail, teamId);
        }
        return registrationRepository.findByTeamId(teamId).stream()
                .map(RegistrationViewMapper::toTeamView)
                .toList();
    }

    List<EventRegistrationPlayer> findAssignmentsForPlayer(Long playerId) {
        return eventRegPlayerRepository.findByPlayerId(playerId);
    }

    long countForEvent(Long eventId) {
        return registrationRepository.countByEventId(eventId);
    }

    // ========== helpers ==========

    private Team requireManagedTeam(String email, Long teamId) {
        User user = authHelper.requireUser(email);
        if (user.getRole() == UserRole.ADMIN) {
            return teamRepository.findById(teamId)
                    .orElseThrow(() -> new IllegalStateException("Team not found"));
        }
        return authHelper.requireStaffMember(user.getId(), teamId).getTeam();
    }

    private boolean isAdmin(String email) {
        return authHelper.requireUser(email).getRole() == UserRole.ADMIN;
    }

    private void requireAdmin(String email) {
        if (!isAdmin(email)) {
            throw new AccessDeniedException("Only administrators can perform this action");
        }
    }

    private void assertNotAlreadyRegistered(Long eventId, Long teamId) {
        registrationRepository.findByEventIdAndTeamId(eventId, teamId).ifPresent(r -> {
            throw new IllegalStateException("Team is already registered for this event");
        });
    }

    private void notifyHeadCoachSafe(EventRegistration reg) {
        try {
            Team team = reg.getTeam();
            if (team == null) return;
            List<TeamStaff> heads = teamStaffRepository.findByTeamIdAndRoleWithUser(
                    team.getId(), TeamStaffRole.HEAD_COACH);
            if (heads.isEmpty()) return;
            User coach = heads.get(0).getUser();
            if (coach == null || coach.getEmail() == null) return;
            String firstName = coach.getFirstName() != null ? coach.getFirstName() : coach.getEmail();
            String eventName = reg.getEvent() != null ? reg.getEvent().getName() : "the event";
            String status = humanStatus(reg.getStatus());
            emailPort.sendTeamRegistrationNotice(coach.getEmail(), firstName, team.getName(), eventName, status);
        } catch (Exception e) {
            log.error("Failed to send team registration notice for reg {}: {}",
                    reg.getId(), e.getMessage());
            // Best-effort audit trail so admins can see transitions whose notification
            // emails were silently lost (mirrors #227 pattern used on the individual side).
            try {
                auditService.logAction(
                        "EVENT_REGISTRATIONS",
                        reg.getId(),
                        "EMAIL_FAILED",
                        null,
                        Map.<String, Object>of("status", String.valueOf(reg.getStatus()),
                                "error", String.valueOf(e.getMessage())),
                        "Team registration status updated to " + reg.getStatus()
                                + " but notification email could not be delivered: "
                                + e.getMessage());
            } catch (Exception auditEx) {
                log.error("Failed to write EMAIL_FAILED audit entry for reg {}: {}",
                        reg.getId(), auditEx.getMessage());
            }
        }
    }

    private static String humanStatus(String status) {
        if (status == null || status.isEmpty()) return "";
        String lower = status.toLowerCase().replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private void syncRoster(EventRegistration reg, List<Long> playerIds) {
        // Preserve existing slots and their purchased coverage. Reinserting a retained
        // player before Hibernate deletes the old row violates the unique pair.
        var additions = new LinkedHashSet<>(playerIds);
        for (EventRegistrationPlayer slot : List.copyOf(reg.getRegistrationPlayers())) {
            if (!additions.remove(slot.getPlayer().getId())) {
                reg.removeRegistrationPlayer(slot);
            }
        }
        if (additions.isEmpty()) return;
        for (Player player : playerRepository.findAllById(List.copyOf(additions))) {
            // BaseEntity equality treats two unsaved rows as equal. Set both
            // sides directly so a contains() check cannot drop the second slot.
            reg.getRegistrationPlayers().add(EventRegistrationPlayer.builder()
                    .eventRegistration(reg).player(player).build());
        }
    }
}
