package com.dtached.checkin.api.response;

import com.dtached.checkin.domain.entity.CheckInResolveReason;
import com.dtached.checkin.domain.entity.CheckInStatus;

import java.time.LocalDateTime;

/** Single row of the admin resolve queue (issue #866). */
public record CheckInQueueItem(
        Long checkInId,
        Long playerId,
        Long teamId,
        Long divisionId,
        CheckInStatus status,
        CheckInResolveReason resolvedReason,
        LocalDateTime resolvedAt,
        Long resolvedByUserId,
        LocalDateTime createdAt
) {}
