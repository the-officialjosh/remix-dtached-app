package com.dtached.registration.application.eligibility.rules;

import com.dtached.registration.application.eligibility.EligibilityContext;
import com.dtached.registration.application.eligibility.EligibilityReason;
import com.dtached.registration.application.eligibility.EligibilityRule;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Player's {@code activeCardTier} must be at least the event's
 * {@code requiredCardTier} (#881 H.10).
 */
@Component
public class CardTierRule implements EligibilityRule {

    @Override
    public Optional<EligibilityReason> evaluate(EligibilityContext ctx) {
        if (ctx.player() == null || ctx.event() == null) {
            return Optional.empty();
        }
        Integer playerTier = ctx.player().getActiveCardTier();
        Integer requiredTier = ctx.event().getRequiredCardTier();
        int have = playerTier == null ? 1 : playerTier;
        int need = requiredTier == null ? 1 : requiredTier;
        if (have < need) {
            return Optional.of(EligibilityReason.CARD_TIER_INSUFFICIENT);
        }
        return Optional.empty();
    }
}
