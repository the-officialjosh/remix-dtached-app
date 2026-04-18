package com.dtached.registration.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.domain.value.RegistrationCounts;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.domain.value.RegistrationView;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import com.dtached.team.domain.entity.Team;

/**
 * The single entry-point for registering / updating / cancelling event registrations,
 * regardless of whether the registration is team-owned or player-owned.
 *
 * <p>Replaces the old {@code EventRegistrationService} with its dual method pairs
 * ({@code registerTeam}/{@code registerPlayer}, {@code updateRegistrationStatus}/
 * {@code updatePlayerRegStatus}) and the {@code List<Object>} return type from
 * {@code getMyRegistrations}.
 *
 * <p>Internal split: this class holds only cross-cutting orchestration (dispatch,
 * cross-model merge, auth/user lookup). All persistence is delegated to two
 * package-private handlers:
 * <ul>
 *   <li>{@link TeamRegistrationHandler} — owns team-side repos</li>
 *   <li>{@link IndividualRegistrationHandler} — owns player-side repos</li>
 * </ul>
 *
 * <p>Callers must use only this service; the handlers are not accessible from outside
 * the {@code registration} package.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class RegistrationService {  // intentionally non-final: Spring CGLIB proxy required for @Transactional

    private final TeamRegistrationHandler teamHandler;
    private final IndividualRegistrationHandler individualHandler;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;

    // ========== write ==========

    /**
     * Create a new registration. Dispatches on the sealed intent variant.
     *
     * @throws IllegalStateException    if the event is closed, past deadline, or the
     *                                  registrant is a duplicate
     * @throws IllegalArgumentException on bad payload (e.g. wrong package scope)
     * @throws org.springframework.security.access.AccessDeniedException
     *                                  if the actor is not authorized for this intent
     */
    public RegistrationView register(RegistrationIntent intent, String actorEmail) {
        return switch (intent) {
            case RegistrationIntent.TeamIntent team       -> teamHandler.register(team, actorEmail);
            case RegistrationIntent.IndividualIntent ind  -> individualHandler.register(ind, actorEmail);
        };
    }

    /**
     * Replace mutable fields of an existing registration. The handle's kind must match
     * the intent variant — attempting to update a team registration with an
     * {@link RegistrationIntent.IndividualIntent} (or vice versa) is an error.
     */
    public RegistrationView update(RegistrationHandle handle,
                                   RegistrationIntent intent,
                                   String actorEmail) {
        return switch (intent) {
            case RegistrationIntent.TeamIntent team -> {
                requireMatchingKind(handle, RegistrationView.Kind.TEAM);
                yield teamHandler.update(handle.id(), team, actorEmail);
            }
            case RegistrationIntent.IndividualIntent ind -> {
                requireMatchingKind(handle, RegistrationView.Kind.INDIVIDUAL);
                yield individualHandler.update(handle.id(), ind, actorEmail);
            }
        };
    }

    /**
     * Admin-only workflow transition (e.g. PENDING → ACCEPTED).
     */
    public RegistrationView transition(RegistrationHandle handle, String newStatus, String actorEmail) {
        return switch (handle.kind()) {
            case TEAM        -> teamHandler.transition(handle.id(), newStatus, actorEmail);
            case INDIVIDUAL  -> individualHandler.transition(handle.id(), newStatus, actorEmail);
            case TEAM_ASSIGNED -> throw new IllegalArgumentException(
                    "TEAM_ASSIGNED is not a mutable kind");
        };
    }

    /**
     * Cancel a registration. Callable by an admin, or by the owner (team → managing
     * coach; individual → the player themselves).
     */
    public void cancel(RegistrationHandle handle, String actorEmail) {
        switch (handle.kind()) {
            case TEAM        -> teamHandler.cancel(handle.id(), actorEmail);
            case INDIVIDUAL  -> individualHandler.cancel(handle.id(), actorEmail);
            case TEAM_ASSIGNED -> throw new IllegalArgumentException(
                    "TEAM_ASSIGNED is not a mutable kind");
        }
    }

    // ========== read ==========

    @Transactional(readOnly = true)
    public Optional<RegistrationView> find(RegistrationHandle handle) {
        return switch (handle.kind()) {
            case TEAM        -> teamHandler.find(handle.id()).map(v -> v);
            case INDIVIDUAL  -> individualHandler.find(handle.id()).map(v -> v);
            case TEAM_ASSIGNED -> Optional.empty();
        };
    }

    /**
     * All registrations for an event — both team and individual — merged into one list.
     */
    @Transactional(readOnly = true)
    public List<RegistrationView> listForEvent(Long eventId) {
        List<RegistrationView> out = new ArrayList<>();
        out.addAll(teamHandler.listForEvent(eventId));
        out.addAll(individualHandler.listForEvent(eventId));
        return out;
    }

    /**
     * All registrations visible to a user: their own individual registrations plus
     * any team-registration slots a coach assigned them to. Same event is deduplicated,
     * preferring the player-owned (individual) record.
     *
     * <p>This is the method that powers {@code GET /events/my-registrations}.
     * Previously returned {@code List<Object>} (PlayerEventRegDTO + raw Map).
     */
    @Transactional(readOnly = true)
    public List<RegistrationView> listForUser(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) return List.of();
        User user = userOpt.get();

        List<RegistrationView> out = new ArrayList<>();
        Set<Long> seenEventIds = new HashSet<>();

        // 1. Direct individual registrations.
        for (RegistrationView.IndividualView iv : individualHandler.listForUser(user.getId())) {
            out.add(iv);
            seenEventIds.add(iv.eventId());
        }

        // 2. Team-assigned slots (coach-assigned roster). Dedup per event.
        Player player = playerRepository.findFirstByUserId(user.getId()).orElse(null);
        if (player != null) {
            for (var slot : teamHandler.findAssignmentsForPlayer(player.getId())) {
                Long eid = slot.getEventRegistration() != null
                        ? slot.getEventRegistration().getEvent().getId() : null;
                if (eid == null || seenEventIds.contains(eid)) continue;
                out.add(RegistrationViewMapper.toTeamAssignedView(slot));
                seenEventIds.add(eid);
            }
        }

        return out;
    }

    /**
     * Team registrations a coach manages (one or more teams), filtered by teamId.
     * Admins see any team's registrations.
     */
    @Transactional(readOnly = true)
    public List<RegistrationView.TeamView> listForTeam(Long teamId, String actorEmail) {
        return teamHandler.listForTeam(teamId, actorEmail);
    }

    /**
     * Fetch the single team registration for a given event + team in one indexed
     * query instead of loading all registrations and filtering in memory.
     *
     * <p>The actor must manage {@code teamId} (or be an admin); the same ownership
     * check performed by {@link #listForTeam} is preserved here.
     *
     * @return an {@link Optional} containing the view when the registration exists,
     *         or empty when the team has not registered for this event
     * @throws org.springframework.security.access.AccessDeniedException if the actor
     *         does not own the team
     */
    @Transactional(readOnly = true)
    public Optional<RegistrationView.TeamView> findTeamRegistration(Long eventId, Long teamId, String actorEmail) {
        return teamHandler.findByEventAndTeam(eventId, teamId, actorEmail);
    }

    /**
     * Aggregate counts (teams + individuals) for a single event.
     */
    @Transactional(readOnly = true)
    public RegistrationCounts count(Long eventId) {
        return RegistrationCounts.of(
                teamHandler.countForEvent(eventId),
                individualHandler.countForEvent(eventId));
    }

    // ========== helpers ==========

    private void requireMatchingKind(RegistrationHandle handle, RegistrationView.Kind expected) {
        if (!Objects.equals(handle.kind(), expected)) {
            throw new IllegalArgumentException(
                    "Handle kind " + handle.kind() + " does not match intent " + expected);
        }
    }
}
