package com.dtached.payment.application.checkout;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Enumeration of the named pricing tiers the checkout layer knows about. Keeps
 * the string key out of strategy code so a typo can't silently look up the
 * wrong tier.
 */
class PricingTierCodeTest {

    @Test
    void playerCardTierExposesDatabaseName() {
        assertThat(PricingTierCode.PLAYER_CARD.dbName()).isEqualTo("PLAYER_CARD");
    }

    @Test
    void fromDbNameParsesKnownTierName() {
        assertThat(PricingTierCode.fromDbName("PLAYER_CARD"))
                .contains(PricingTierCode.PLAYER_CARD);
    }

    @Test
    void fromDbNameReturnsEmptyForUnknown() {
        assertThat(PricingTierCode.fromDbName("NOT_A_REAL_TIER"))
                .isEmpty();
    }

    @Test
    void fromDbNameReturnsEmptyForNull() {
        assertThat(PricingTierCode.fromDbName(null)).isEmpty();
    }
}
