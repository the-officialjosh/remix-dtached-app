package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Game status counts widget for the admin operations overview (K.7, issue #844).
 *
 * <p>Statuses are bucketed as follows for ops readability:
 * <ul>
 *   <li>{@code liveCount} — LIVE + HALFTIME (halftime is operationally still
 *       "in progress"; both statuses require live-ops attention)</li>
 *   <li>{@code finalCount} — FINAL + FORFEIT + NO_CONTEST (all terminal
 *       completed states that require no further action)</li>
 *   <li>{@code postponedCount} — POSTPONED (requires rescheduling)</li>
 *   <li>{@code cancelledCount} — CANCELLED</li>
 *   <li>{@code scheduledCount} — SCHEDULED (future games not yet started)</li>
 * </ul>
 *
 * <p>Top-level counts are the sums of all {@link EventBucket} rows.
 * The {@code byEvent} list follows the same sort order as the repository
 * query: named-event buckets first (ordered by eventId), null-event bucket last.
 */
@Data
@Builder
public class GameStatusCountsDTO {

    /** Total non-deleted games across all events. */
    private long totalGames;

    /** Games with status LIVE or HALFTIME. */
    private long liveCount;

    /** Games with status FINAL, FORFEIT, or NO_CONTEST. */
    private long finalCount;

    /** Games with status POSTPONED. */
    private long postponedCount;

    /** Games with status CANCELLED. */
    private long cancelledCount;

    /** Games with status SCHEDULED (not yet started). */
    private long scheduledCount;

    /** Per-event breakdown; same bucketing rules as the top-level counters. */
    private List<EventBucket> byEvent;

    /**
     * Per-event game status summary row.
     *
     * <p>{@code eventId} and {@code eventName} are {@code null} for games
     * not linked to any event (the null-event bucket is always last).
     */
    @Data
    @Builder
    public static class EventBucket {

        /** Event id; may be null for games not attached to an event. */
        private Long eventId;

        /** Event name; null when {@code eventId} is null. */
        private String eventName;

        /** Total game count for this bucket. */
        private long totalGames;

        /** LIVE + HALFTIME count for this bucket. */
        private long liveCount;

        /** FINAL + FORFEIT + NO_CONTEST count for this bucket. */
        private long finalCount;

        /** POSTPONED count for this bucket. */
        private long postponedCount;

        /** CANCELLED count for this bucket. */
        private long cancelledCount;

        /** SCHEDULED count for this bucket. */
        private long scheduledCount;
    }
}
