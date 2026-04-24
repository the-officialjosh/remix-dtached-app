package com.dtached.checkin.api.request;

import com.dtached.checkin.application.service.CheckInResolveService.BulkAction;
import com.dtached.checkin.domain.entity.CheckInResolveReason;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Body for {@code POST /api/events/{eventId}/check-in/queue/bulk-resolve}.
 * {@code reason} is required when {@code action == DENY}; the service enforces
 * that invariant and returns 400 if violated.
 */
public record BulkResolveRequest(
        @NotEmpty List<Long> checkInIds,
        @NotNull BulkAction action,
        CheckInResolveReason reason,
        @Size(max = 1000) String notes
) {}
