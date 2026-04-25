package com.dtached.admin.api.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Admin reconciliation read model — one row per Payment in the selected
 * window, enriched with the registration + event join and tagged with a
 * {@code discrepancyType} when the row fails one of the reconciliation
 * invariants. The flat {@link Summary} aggregate lets the UI render
 * whole-window totals without reducing {@link #rows} on the client.
 *
 * <p>Discrepancy types surfaced by the service:
 * <ul>
 *   <li>{@code UNPROCESSED_EVENT} — status COMPLETED but neither
 *       {@code stripeSessionId} nor {@code stripePaymentIntentId} is set.
 *       A webhook almost certainly failed to persist the Stripe ID.</li>
 *   <li>{@code ORPHANED_CHARGE} — payment has a Stripe ref and the
 *       paymentType implies an event registration
 *       (TEAM_ENTRY / INDIVIDUAL_REGISTRATION / PACKAGE_UPGRADE) but
 *       {@code eventRegistrationId} is null. Money was taken without
 *       a registration tie-back.</li>
 * </ul>
 *
 * <p>Issue #856.
 */
public record ReconciliationResponse(
        List<Row> rows,
        Summary summary
) {
    public record Row(
            Long paymentId,
            String stripeSessionId,
            String stripePaymentIntentId,
            Integer amountCents,
            String currency,
            String status,
            String paymentType,
            Long eventRegistrationId,
            String eventName,
            String teamName,
            String playerName,
            String userEmail,
            LocalDateTime createdAt,
            LocalDateTime completedAt,
            LocalDateTime refundedAt,
            String discrepancyType
    ) {}

    public record Summary(
            int totalPayments,
            int withStripeRef,
            int withoutStripeRef,
            int discrepancyCount,
            Map<String, Integer> discrepanciesByType
    ) {}
}
