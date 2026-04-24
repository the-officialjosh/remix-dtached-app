package com.dtached.checkin.api.response;

import java.util.List;

/** Paged response wrapper for the check-in list endpoint (issue #855). */
public record CheckInListResponse(
        List<CheckInResponse> results,
        long totalCount,
        int page,
        int pageSize
) {}
