package com.dtached.service.registration;

import com.dtached.model.*;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
import com.dtached.service.TeamAuthorizationHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Team-side of {@link RegistrationService}. Owns:
 * <ul>
 *   <li>{@link EventRegistrationRepository} — the {@code event_registrations} table</li>
 *   <li>{@link EventRegistrationPlayerRepository} — the coach-assigned roster join table</li>
 * </ul>
 *
 * <p>Package-private: callers should go through {@link RegistrationService}, not here.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class TeamRegistrationHandler {

    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final EventRegistrationRepository registrationRepository;
    private final EventRegistrationPlayerRepository eventRegPlayerRepository;
    private final EventPackageRepository packageRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final TeamAuthorizationHelper authHelper;

    // ========== register ==========

    RegistrationView.TeamView register(RegistrationIntent.TeamIntent intent, String actorEmail) {
        TournamentEvent event = eventRepository.findById(intent.eventId())
                .orElseThrow(() -> new IllegalStateException("Event not found"));

        long currentCount = registrationRepository.countByEventId(event.getId());
        RegistrationEventGuards.validateOpenForRegistration(event, currentCount);

        Team team = requireManagedTeam(actorEmail, intent.teamId());
        assertNotAlreadyRegistered(event.getId(), team.getId());

        EventDivision division = resolveDivision(intent.divisionId());
        EventPackage selectedPackage = resolveTeamPackage(intent.packageId(), event.getId());

        EventRegistration reg = EventRegistration.builder()
                .event(event)
                .division(division)
                .team(team)
                .selectedPackage(selectedPackage)
                .status(RegistrationStatusMachine.PENDING)
                .paymentStatus("UNPAID")
                .purchasedSlots(intent.purchasedSlots() != null ? intent.purchasedSlots() : 0)
                .notes(intent.notes())
                .build();

        reg.setRegistrationPlayers(buildRosterSlots(reg, intent.assignedPlayerIds()));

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

        if (intent.packageId() != null) {
            EventPackage pkg = resolveTeamPackage(intent.packageId(), reg.getEvent().getId());
            reg.setSelectedPackage(pkg);
        }

        if (intent.divisionId() != null) {
            reg.setDivision(resolveDivision(intent.divisionId()));
        }

        if (intent.notes() != null) {
            reg.setNotes(intent.notes());
        }

        // Roster replacement: clear + repopulate. OrphanRemoval takes care of deletion.
        reg.getRegistrationPlayers().clear();
        reg.getRegistrationPlayers().addAll(buildRosterSlots(reg, intent.assignedPlayerIds()));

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

    private EventDivision resolveDivision(Long divisionId) {
        if (divisionId == null) return null;
        return divisionRepository.findById(divisionId).orElse(null);
    }

    private EventPackage resolveTeamPackage(Long packageId, Long eventId) {
        if (packageId == null) return null;
        EventPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Package not found"));
        RegistrationEventGuards.validatePackageScope(
                pkg, RegistrationEventGuards.SCOPE_TEAM, eventId);
        return pkg;
    }

    private List<EventRegistrationPlayer> buildRosterSlots(EventRegistration reg, List<Long> playerIds) {
        if (playerIds == null || playerIds.isEmpty()) {
            return new ArrayList<>();
        }
        List<Player> players = playerRepository.findAllById(playerIds);
        List<EventRegistrationPlayer> slots = new ArrayList<>(players.size());
        for (Player p : players) {
            slots.add(EventRegistrationPlayer.builder()
                    .eventRegistration(reg)
                    .player(p)
                    .build());
        }
        return slots;
    }
}
