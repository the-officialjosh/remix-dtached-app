package com.dtached.registration.application.eligibility.config.api;

import com.dtached.registration.application.eligibility.config.EligibilityRuleType;

import java.time.LocalDateTime;

public record EligibilityConfigRuleResponse(
        EligibilityRuleType ruleType,
        boolean enabled,
        String value,
        boolean overridden,
        LocalDateTime updatedAt
) {}
