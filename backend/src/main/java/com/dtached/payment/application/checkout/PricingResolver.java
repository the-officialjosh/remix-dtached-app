package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.dtached.team.domain.entity.Team;

/**
 * Narrow pricing lookup for named {@link PricingTier} rows (currently just
 * {@code PLAYER_CARD}). Team-entry and package-upgrade flows price via
 * {@link com.dtached.payment.port.EventGateway#quotePackage} — this resolver
 * is the only thing in the checkout layer that touches
 * {@link PricingTierRepository}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PricingResolver {

    private final PricingTierRepository pricingTierRepository;

    /**
     * Fetch the named tier or fail loud. Strategies use the typed
     * {@link PricingTierCode} so a typo can't get this far.
     *
     * @throws IllegalStateException if the tier row is missing from the DB
     */
    public PricingTier requireTier(PricingTierCode code) {
        return pricingTierRepository.findByName(code.dbName())
                .orElseThrow(() -> new IllegalStateException(
                        code.dbName() + " tier not found"));
    }
}
