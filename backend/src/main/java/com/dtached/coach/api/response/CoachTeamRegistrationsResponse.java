package com.dtached.coach.api.response;

import java.util.List;

/**
 * Coach-scoped team registration view with aggregate payment summary.
 * Returned by {@code GET /api/my/coach/teams/{teamId}/registrations}.
 *
 * <p>{@link #registrations} reflect any {@code paymentStatus} query filter
 * applied by the controller; {@link #summary} always counts the full set
 * so the UI can render the whole-team totals regardless of the active filter.
 *
 * <p>Each row now includes a {@link RegistrationPaymentDetailDTO} with the
 * linked Payment entity data (id, amountCents, paidAt, refundedAt, refundReason).
 * Statuses use the {@code RegistrationPaymentStatus} enum semantics
 * (UNPAID | PAID | REFUNDED), not Stripe-layer states.
 *
 * <p>Issue #846.
 */
public record CoachTeamRegistrationsResponse(
        List<RegistrationRow> registrations,
        Summary summary
) {

    /**
     * One registration row with its payment detail attached.
     */
    public record RegistrationRow(
            Long id,
            Long eventId,
            String eventName,
            String status,
            /** Registration-layer payment status: UNPAID | PAID | REFUNDED. */
            String paymentStatus,
            String registeredAt,
            Long teamId,
            String teamName,
            Long divisionId,
            String divisionName,
            Long packageId,
            String packageName,
            Boolean rosterLocked,
            Integer purchasedSlots,
            Integer paidSlots,
            java.math.BigDecimal packagePrice,
            /** Populated when a Payment row is linked; null when none exists yet. */
            RegistrationPaymentDetailDTO payment
    ) {}

    /**
     * Summary counts reflecting the FULL (unfiltered) registration set.
     * Uses RegistrationPaymentStatus semantics: UNPAID | PAID | REFUNDED.
     */
    public record Summary(
            int totalRegistrations,
            int paid,
            int unpaid,
            int refunded
    ) {}
}
