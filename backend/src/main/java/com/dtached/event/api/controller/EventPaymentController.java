package com.dtached.event.api.controller;

import com.dtached.coach.application.service.CoachPaymentQueryService;
import com.dtached.payment.api.response.CoachPaymentDashboardResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only payment view scoped to a single tournament event (issue #825).
 *
 * <p>Authorization: ADMIN callers see all payments for the event. COACH callers
 * see only payments for teams on which they hold {@code TeamStaff} membership.
 * Callers without any relevant membership receive 403 (thrown by
 * {@link CoachPaymentQueryService#listForEvent} as
 * {@link org.springframework.security.access.AccessDeniedException}, remapped
 * to 403 by Spring Security).</p>
 *
 * <p>Controller is deliberately thin — all authorization and assembly logic
 * lives in the service layer.</p>
 */
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventPaymentController {

    private final CoachPaymentQueryService coachPaymentQueryService;

    /**
     * Returns a payment summary for a single event.
     *
     * <p>ADMIN: full view of all teams in the event.<br>
     * COACH: restricted to teams the caller manages in the event.<br>
     * Other roles (PLAYER, anonymous): 403 via the {@code @PreAuthorize}
     * guard — they must use the player-facing {@code /api/payments/my}
     * endpoint instead (out of scope for this PR).</p>
     *
     * @param eventId the tournament event id
     */
    @GetMapping("/{eventId}/payments")
    @PreAuthorize("hasRole('ADMIN') or hasRole('COACH') or hasRole('STAFF')")
    public ResponseEntity<CoachPaymentDashboardResponse> getEventPayments(
            @PathVariable Long eventId,
            Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok(
                coachPaymentQueryService.listForEvent(eventId, authentication.getName(), isAdmin));
    }
}
