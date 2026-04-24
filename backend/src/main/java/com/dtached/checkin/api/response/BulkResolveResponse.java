package com.dtached.checkin.api.response;

import java.util.List;

/** Outcome of {@code POST /queue/bulk-resolve} (issue #866). */
public record BulkResolveResponse(
        int approvedCount,
        int deniedCount,
        List<String> errors
) {}
