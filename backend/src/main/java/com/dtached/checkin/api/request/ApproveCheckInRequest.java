package com.dtached.checkin.api.request;

import jakarta.validation.constraints.Size;

/**
 * Body for {@code POST /api/events/{eventId}/check-in/{checkInId}/approve}.
 * Notes are optional; callers may send an empty body.
 */
public record ApproveCheckInRequest(
        @Size(max = 1000) String notes
) {}
