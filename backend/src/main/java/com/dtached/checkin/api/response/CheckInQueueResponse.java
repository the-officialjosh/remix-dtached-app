package com.dtached.checkin.api.response;

import java.util.List;

/** Paged response for the admin resolve queue (issue #866). */
public record CheckInQueueResponse(
        List<CheckInQueueItem> results,
        long totalCount,
        int page,
        int pageSize
) {}
