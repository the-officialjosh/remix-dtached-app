package com.dtached.payment.application.checkout;

import java.util.Optional;

/**
 * Named pricing tiers the checkout layer knows about.
 *
 * <p>Replaces the bare {@code "PLAYER_CARD"} string literals scattered across
 * the old {@code PaymentService}. The enum's {@link #dbName()} is the value
 * stored in {@code pricing_tiers.name} — keeping the DB string as a separate
 * method means renaming the enum constant doesn't silently change the
 * lookup.</p>
 */
public enum PricingTierCode {

    PLAYER_CARD("PLAYER_CARD");

    private final String dbName;

    PricingTierCode(String dbName) {
        this.dbName = dbName;
    }

    /** The exact string stored in {@code pricing_tiers.name}. */
    public String dbName() {
        return dbName;
    }

    /**
     * Parse a DB name back to its enum — defensive wrapper over
     * {@code valueOf} so legacy rows can't throw an {@code IllegalArgumentException}
     * out of a reporting query.
     */
    public static Optional<PricingTierCode> fromDbName(String dbName) {
        if (dbName == null) {
            return Optional.empty();
        }
        for (PricingTierCode code : values()) {
            if (code.dbName.equals(dbName)) {
                return Optional.of(code);
            }
        }
        return Optional.empty();
    }
}
