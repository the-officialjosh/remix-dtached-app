package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * On-site check-in progress widget for the admin operations overview (K.8, issue #852).
 *
 * <p><strong>Domain adaptation.</strong> {@code event_check_in} rows are created
 * lazily — an operator scans / approves a player and the row is inserted at that
 * moment (see {@code EventCheckInService.recordCheckIn}). The table therefore
 * does <em>not</em> hold the universe of "expected" players for an event;
 * pre-event there are zero rows and the count grows during tournament day.
 *
 * <p>Given that, this widget interprets the spec terms as follows:
 * <ul>
 *   <li>{@code expectedCount} — total number of {@code event_check_in} rows
 *       (the live "attempted-or-completed" set the operator has touched).</li>
 *   <li>{@code checkedInCount} — rows with {@code status = CHECKED_IN}.
 *       These are players cleared to play.</li>
 *   <li>{@code outstandingCount} — rows in any non-{@code CHECKED_IN} status
 *       ({@code PENDING}, {@code FLAGGED}, {@code DENIED}). These are still
 *       work the operator may need to act on, even if {@code DENIED} is final.</li>
 *   <li>{@code completionPercentage} — {@code checkedInCount / expectedCount},
 *       guarded to {@code 0.0} when {@code expectedCount == 0}.</li>
 * </ul>
 *
 * <p>The "expected = total rows" simplification is documented in the repository
 * Javadoc as well; if a future feature seeds {@code event_check_in} rows from
 * the registered roster at event start, this DTO can be reinterpreted without
 * changing its shape — only the meaning of {@code expectedCount} would shift.
 *
 * <p>Top-level counters are the sums of all {@link EventBucket} rows.
 * The {@code byEvent} list follows the same sort order as the repository query:
 * named-event buckets first (ordered by {@code eventId} ascending), null-event
 * bucket last. In practice {@code event_check_in.event_id} is {@code NOT NULL}
 * with a foreign key to {@code tournament_events}, so the null-event bucket is
 * structurally unreachable; it is still represented defensively for symmetry
 * with the other K-group widgets.
 */
@Data
@Builder
public class CheckInProgressDTO {

    /** Total {@code event_check_in} rows across all events. */
    private long expectedCount;

    /** Rows with {@code status = CHECKED_IN}. */
    private long checkedInCount;

    /** Rows with status in {@code (PENDING, FLAGGED, DENIED)}. */
    private long outstandingCount;

    /** {@code checkedInCount / expectedCount}; {@code 0.0} when {@code expectedCount == 0}. */
    private double completionPercentage;

    /**
     * Per-event breakdown; same bucketing rules as the top-level counters.
     * Sorted by {@code eventId} ascending; null-event bucket (if any) last.
     */
    private List<EventBucket> byEvent;

    /**
     * Per-event check-in summary row.
     *
     * <p>{@code eventId} and {@code eventName} are {@code null} for the
     * null-event bucket (see class-level docs). Always last in
     * {@code byEvent} when present.
     */
    @Data
    @Builder
    public static class EventBucket {

        /** Event id; null only for the structurally-unreachable null bucket. */
        private Long eventId;

        /** Event name; null when {@code eventId} is null. */
        private String eventName;

        /** Total check-in rows for this bucket. */
        private long expectedCount;

        /** {@code CHECKED_IN} rows for this bucket. */
        private long checkedInCount;

        /** Non-{@code CHECKED_IN} rows for this bucket. */
        private long outstandingCount;

        /** {@code checkedInCount / expectedCount}; {@code 0.0} when zero rows. */
        private double completionPercentage;
    }
}
