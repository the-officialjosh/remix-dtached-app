package com.dtached.registration.application.eligibility.config;

/**
 * Rule-type identifiers for per-event eligibility overrides (issue #885 H.11).
 *
 * <p>Each value names a single configurable behaviour. Rule beans consult
 * {@code EventEligibilityConfigService} with one of these keys to decide
 * whether they should run, or to pick up a numeric threshold. The
 * {@link ValueType} helper tells the service what shape a stored override's
 * {@code value} column is expected to take so invalid user input can be
 * rejected before it is persisted.
 */
public enum EligibilityRuleType {

    /** Require the (player, event) registration to be fully paid before a new attempt. */
    REQUIRE_PAYMENT(ValueType.BOOLEAN),

    /** Require the player's card tier to meet the event's {@code required_card_tier}. */
    REQUIRE_CARD_VERIFY(ValueType.BOOLEAN),

    /** Allow a player to register in more than one division of the same event. */
    ALLOW_DUPLICATE_DIVISION(ValueType.BOOLEAN),

    /** Allow a player to register on more than one team in the same event. */
    ALLOW_DUPLICATE_TEAM(ValueType.BOOLEAN),

    /** Minutes before start after which a division's roster is frozen. */
    FREEZE_DIVISION_AFTER_MINUTE(ValueType.INT),

    /** Hard cap on players per team for this event. */
    MAX_PLAYERS_PER_TEAM(ValueType.INT),

    /** Minimum player age (years) for this event. */
    MIN_AGE(ValueType.INT),

    /** Grace window (minutes) applied to registration deadlines. */
    GRACE_PERIOD_MINUTES(ValueType.INT);

    private final ValueType valueType;

    EligibilityRuleType(ValueType valueType) {
        this.valueType = valueType;
    }

    public ValueType expectedValueType() {
        return valueType;
    }

    /** Allowed shapes for the rule's {@code value} column. */
    public enum ValueType {
        BOOLEAN,
        INT,
        NONE
    }
}
