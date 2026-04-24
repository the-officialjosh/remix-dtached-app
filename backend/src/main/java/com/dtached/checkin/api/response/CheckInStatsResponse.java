package com.dtached.checkin.api.response;

/**
 * Aggregate check-in progress for a single event (issue #855).
 *
 * <p>{@code totalPlayers} is the sum of the four status buckets in the MVP —
 * it deliberately does not cross-join {@code event_registration} to count every
 * roster slot, because flagged rows without a registration still need to count.
 * {@code percentageComplete} is {@code totalCheckedIn / max(totalPlayers, 1)}.
 */
public record CheckInStatsResponse(
        long totalCheckedIn,
        long totalPending,
        long totalFlagged,
        long totalDenied,
        long totalPlayers,
        double percentageComplete
) {}
