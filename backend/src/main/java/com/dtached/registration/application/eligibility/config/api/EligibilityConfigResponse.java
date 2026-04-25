package com.dtached.registration.application.eligibility.config.api;

import java.util.List;

public record EligibilityConfigResponse(
        Long eventId,
        List<ResolvedRuleDto> rules
) {}
