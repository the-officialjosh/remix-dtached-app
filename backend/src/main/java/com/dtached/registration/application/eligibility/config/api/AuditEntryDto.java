package com.dtached.registration.application.eligibility.config.api;

import com.dtached.registration.application.eligibility.config.EligibilityRuleType;

import java.time.LocalDateTime;

public record AuditEntryDto(
        Long id,
        EligibilityRuleType ruleType,
        Boolean oldEnabled,
        Boolean newEnabled,
        String oldValue,
        String newValue,
        String reason,
        LocalDateTime changedAt,
        Long changedByUserId
) {}
