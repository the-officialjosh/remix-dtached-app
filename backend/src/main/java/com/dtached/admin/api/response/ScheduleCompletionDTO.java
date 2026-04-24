package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Schedule completion widget for the admin operations overview (K.6, issue #839).
 *
 * <p>A game is considered "scheduled" when its {@code startTime} is non-null and its
 * {@code status} is not {@code postponed} or {@code cancelled}. Counts are read-only
 * aggregates — no Stripe data, no player PII.
 *
 * <p>{@code completionPercentage} is a fraction in [0, 1]; returns {@code 0.0} when
 * {@code totalGames == 0} to guard against division-by-zero.
 */
@Data
@Builder
public class ScheduleCompletionDTO {

    /** Total number of non-deleted game rows across all events. */
    private long totalGames;

    /**
     * Games that count as "scheduled": {@code startTime IS NOT NULL} and
     * {@code status NOT IN ('postponed','cancelled')}.
     */
    private long scheduledGames;

    /**
     * Fraction of games that are scheduled: {@code scheduledGames / totalGames}.
     * Returns {@code 0.0} when {@code totalGames == 0}.
     */
    private double completionPercentage;

    /** Per-event breakdown. */
    private List<EventBucket> byEvent;

    /**
     * Per-event schedule summary row.
     *
     * <p>{@code eventId} and {@code eventName} are {@code null} for games
     * not linked to any event.
     */
    @Data
    @Builder
    public static class EventBucket {

        /** Event id; may be null for games not attached to an event. */
        private Long eventId;

        /** Event name; null when {@code eventId} is null. */
        private String eventName;

        /** Total game count for this event bucket. */
        private long totalGames;

        /** Scheduled game count for this event bucket. */
        private long scheduledGames;

        /**
         * {@code scheduledGames / totalGames} for this bucket; {@code 0.0} if
         * {@code totalGames == 0}.
         */
        private double completionPercentage;
    }
}
