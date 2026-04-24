package com.dtached.checkin.api.request;

import com.dtached.checkin.domain.entity.CheckInResolveReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body for {@code POST /api/events/{eventId}/check-in/{checkInId}/deny}.
 * Reason is required and persisted on the row so admins can audit denials later.
 */
public record DenyCheckInRequest(
        @NotNull CheckInResolveReason reason,
        @Size(max = 1000) String notes
) {}
