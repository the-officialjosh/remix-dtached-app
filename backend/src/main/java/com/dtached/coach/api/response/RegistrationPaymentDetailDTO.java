package com.dtached.coach.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

/**
 * Slim payment detail attached per registration in the coach event-registration
 * list ({@code GET /api/my/coach/teams/{teamId}/registrations}).
 *
 * <p>Null is emitted as {@code null} (not omitted) so the frontend can
 * distinguish "has a payment row" vs "no payment row yet". Fields that are
 * null because the payment hasn't reached that state (e.g. {@code refundedAt}
 * on a COMPLETED payment) are suppressed by {@link JsonInclude}.
 *
 * <p>Issue #846. Note: {@code refund_amount_cents} and {@code refund_id} are
 * intentionally absent — they do not exist in the schema.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RegistrationPaymentDetailDTO(
        Long id,
        /** Registration-layer status: UNPAID | PAID | REFUNDED. */
        String status,
        Integer amountCents,
        LocalDateTime paidAt,
        LocalDateTime refundedAt,
        String refundReason
) {}
