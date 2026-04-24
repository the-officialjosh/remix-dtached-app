package com.dtached.payment.api.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-model payload for {@code GET /api/my/coach/payments/dashboard}
 * (issue #825). Aggregates payment rows across every team on which the
 * caller holds a {@code TeamStaff} membership plus the caller's own
 * PLAYER_CARD_BY_COACH purchases, and pre-computes the summary totals the
 * coach dashboard renders.
 *
 * <p>Deliberately flat: downstream consumers — web coach dashboard,
 * future mobile app — don't need to re-derive {@code eventName} or
 * {@code pendingCount} client-side. Centralising the derivation here keeps
 * the query layer honest about which fields are actually addressable.</p>
 */
public record CoachPaymentDashboardResponse(
        List<Entry> payments,
        Totals totals) {

    public record Entry(
            Long id,
            Integer amountCents,
            String currency,
            String status,
            String paymentType,
            String playerName,
            String teamName,
            String eventName,
            String description,
            LocalDateTime paymentDate,
            LocalDateTime completedAt,
            LocalDateTime refundedAt,
            String refundReason) {
    }

    public record Totals(
            long totalCount,
            long totalRevenueCents,
            long pendingCount,
            long completedCount,
            long refundedCount) {
    }
}
