package com.dtached.checkin.api.response;

import com.dtached.checkin.domain.entity.CheckInResolveReason;
import com.dtached.checkin.domain.entity.CheckInStatus;

import java.time.LocalDateTime;

/**
 * Returned by {@code approve} and {@code deny} endpoints. Mirrors
 * {@link CheckInQueueItem} with the {@code updatedAt} timestamp added so the
 * UI can confirm the write without a follow-up fetch.
 */
public record CheckInResolveResponse(
        Long checkInId,
        Long playerId,
        Long teamId,
        Long divisionId,
        CheckInStatus status,
        CheckInResolveReason resolvedReason,
        LocalDateTime resolvedAt,
        Long resolvedByUserId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
