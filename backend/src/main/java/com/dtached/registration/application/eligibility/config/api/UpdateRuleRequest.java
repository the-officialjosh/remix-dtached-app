package com.dtached.registration.application.eligibility.config.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Body for {@code POST /api/staff/events/{eventId}/eligibility-config/{ruleType}}.
 * {@code reason} is mandatory — every override must be explained for audit.
 */
public record UpdateRuleRequest(
        @NotNull Boolean enabled,
        String value,
        @NotBlank String reason
) {}
