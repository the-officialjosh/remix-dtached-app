package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Payment completion widget for the admin operations overview (K.5, issue #834).
 *
 * <p>Exposes aggregate counts and CAD revenue totals only — no Stripe session or
 * intent IDs, no player/user PII, and no card data. Amounts are stored as cents
 * (integer) to avoid floating-point rounding in financial totals.
 *
 * <p>Status buckets mirror the values written by {@code PaymentService}:
 * PENDING / COMPLETED / REFUNDED / PARTIALLY_REFUNDED / FAILED / DISPUTED.
 */
@Data
@Builder
public class PaymentCompletionDTO {

    /** Total number of non-deleted payment rows. */
    private long totalPayments;

    /** Payments with status = COMPLETED. */
    private long paidCount;

    /** Payments with status = PENDING. */
    private long pendingCount;

    /** Payments with status = FAILED or DISPUTED. */
    private long failedCount;

    /** Payments with status = REFUNDED or PARTIALLY_REFUNDED. */
    private long refundedCount;

    /**
     * Fraction of payments that are completed: {@code paidCount / totalPayments}.
     * Returns {@code 0.0} when {@code totalPayments == 0}.
     */
    private double completionPercentage;

    /** Sum of {@code amountCents} for COMPLETED payments, in CAD cents. */
    private long totalRevenueCents;

    /** Sum of {@code amountCents} for PENDING + COMPLETED payments, in CAD cents. */
    private long expectedRevenueCents;

    /** Currency code — always "CAD" for this platform. */
    private String currency;

    /** Per-event breakdown (counts + revenue aggregates). */
    private List<EventBucket> byEvent;

    /**
     * Per-event payment summary row.
     *
     * <p>{@code eventId} and {@code eventName} are {@code null} for payments
     * not linked to any event registration.
     */
    @Data
    @Builder
    public static class EventBucket {
        /** Event id; may be null for payments not attached to an event. */
        private Long eventId;

        /** Event name; null when {@code eventId} is null. */
        private String eventName;

        /** Total payment count for this event bucket. */
        private long totalPayments;

        /** Completed payment count for this event bucket. */
        private long paidCount;

        /** Sum of {@code amountCents} for COMPLETED payments in this bucket. */
        private long totalRevenueCents;

        /**
         * {@code paidCount / totalPayments} for this bucket; {@code 0.0} if
         * {@code totalPayments == 0}.
         */
        private double completionPercentage;
    }
}
