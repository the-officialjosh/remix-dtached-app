package com.dtached.registration.application.eligibility.config;

/**
 * Return shape for {@link EventEligibilityConfigService#resolveForEvent}:
 * the effective (merged) view of a rule for a specific event.
 *
 * <p>{@code overridden} is {@code true} when an explicit row exists for this
 * (event, ruleType) pair — callers use it to distinguish "admin changed the
 * default" from "defaulted".
 */
public record ResolvedRule(
        EligibilityRuleType ruleType,
        boolean enabled,
        String value,
        boolean overridden
) {}
