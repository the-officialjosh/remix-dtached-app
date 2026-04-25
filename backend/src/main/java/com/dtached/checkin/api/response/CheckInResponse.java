package com.dtached.checkin.api.response;

import com.dtached.checkin.domain.entity.CheckInStatus;

import java.time.LocalDateTime;

/** Single check-in row in the API contract (issue #855). */
public record CheckInResponse(
        Long checkInId,
        Long eventId,
        Long playerId,
        Long teamId,
        Long divisionId,
        CheckInStatus status,
        Long checkedInByUserId,
        LocalDateTime createdAt
) {}
