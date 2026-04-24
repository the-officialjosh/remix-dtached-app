package com.dtached.registration.application.eligibility.config.api;

import java.util.List;

public record EligibilityConfigHistoryResponse(
        List<AuditEntryDto> results,
        long totalCount,
        int page,
        int pageSize
) {}
