package com.dtached.auth.application.security;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserEventScopeRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.shared.domain.enums.UserEventScopeType;
import com.dtached.shared.domain.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * SpEL-callable authorization evaluator for staff-side endpoints. Registered
 * as bean {@code staffPermissionEvaluator} so {@code @PreAuthorize} expressions
 * can invoke it directly:
 *
 * <pre>{@code
 * @PreAuthorize("@staffPermissionEvaluator.isStaffOrAdmin(authentication)")
 * @PreAuthorize("@staffPermissionEvaluator.hasEventScope(#eventId, 'SCORER', authentication)")
 * }</pre>
 *
 * <p>Extracted from duplicated {@code hasAnyRole('ADMIN', 'STAFF')} checks on
 * 9 {@link com.dtached.team.api.controller.StaffController} endpoints (#875)
 * and layered with per-event {@link UserEventScopeType} grants from V84 (#884).
 *
 * <p>ADMIN callers always bypass scope checks; they are the league operators
 * who grant scopes in the first place.
 */
@Component("staffPermissionEvaluator")
@RequiredArgsConstructor
public class StaffPermissionEvaluator {

    private final UserRepository userRepository;
    private final UserEventScopeRepository userEventScopeRepository;
    private final GameRepository gameRepository;

    /** True if the caller holds global ADMIN or STAFF role. */
    public boolean isStaffOrAdmin(Authentication authentication) {
        UserRole role = resolveRole(authentication);
        return role == UserRole.ADMIN || role == UserRole.STAFF;
    }

    /**
     * True if the caller can act on {@code eventId} under {@code scope}.
     * ADMIN always passes. Otherwise the user must hold a non-revoked
     * {@link com.dtached.auth.domain.entity.UserEventScope} of the requested
     * type on the event.
     *
     * @param eventId the tournament event id
     * @param scope   the {@link UserEventScopeType} name (string form so SpEL
     *                literals work)
     */
    public boolean hasEventScope(Long eventId, String scope, Authentication authentication) {
        if (eventId == null || scope == null) return false;
        User user = resolveUser(authentication);
        if (user == null) return false;
        if (user.getRole() == UserRole.ADMIN) return true;
        UserEventScopeType type;
        try {
            type = UserEventScopeType.valueOf(scope);
        } catch (IllegalArgumentException e) {
            return false;
        }
        return !userEventScopeRepository
                .findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(user.getId(), eventId, type)
                .isEmpty();
    }

    /**
     * True if the caller may mutate live-game state (scores, clock, plays,
     * corrections) on the event that owns {@code gameId} — plan C.12 / #814.
     *
     * <p>Gate for every scoring endpoint: coaches must never pass, and staff
     * must hold a non-revoked SCORER or ADMIN scope on the specific event.
     * Global ADMIN role bypasses the per-event check entirely.
     */
    public boolean canScoreGame(Long gameId, Authentication authentication) {
        if (gameId == null) return false;
        User user = resolveUser(authentication);
        if (user == null) return false;
        if (user.getRole() == UserRole.ADMIN) return true;
        Optional<Game> game = gameRepository.findById(gameId);
        if (game.isEmpty() || game.get().getEvent() == null) return false;
        Long eventId = game.get().getEvent().getId();
        boolean scorer = !userEventScopeRepository
                .findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                        user.getId(), eventId, UserEventScopeType.SCORER)
                .isEmpty();
        boolean eventAdmin = !userEventScopeRepository
                .findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                        user.getId(), eventId, UserEventScopeType.ADMIN)
                .isEmpty();
        return scorer || eventAdmin;
    }

    private User resolveUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        return userRepository.findByEmail(authentication.getName()).orElse(null);
    }

    private UserRole resolveRole(Authentication authentication) {
        User user = resolveUser(authentication);
        return user != null ? user.getRole() : null;
    }
}
