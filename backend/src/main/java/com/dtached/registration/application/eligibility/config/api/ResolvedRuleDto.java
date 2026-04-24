package com.dtached.registration.application.eligibility.config.api;

import com.dtached.registration.application.eligibility.config.EligibilityRuleType;

public record ResolvedRuleDto(
        EligibilityRuleType ruleType,
        boolean enabled,
        String value,
        boolean overridden
) {}
