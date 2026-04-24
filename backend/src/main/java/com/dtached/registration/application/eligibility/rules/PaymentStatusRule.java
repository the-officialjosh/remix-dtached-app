package com.dtached.registration.application.eligibility.rules;

import com.dtached.registration.application.eligibility.EligibilityContext;
import com.dtached.registration.application.eligibility.EligibilityReason;
import com.dtached.registration.application.eligibility.EligibilityRule;
import com.dtached.registration.application.eligibility.config.EligibilityRuleType;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfigService;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Detects a pre-existing registration for the same (player, event) whose
 * payment has not been completed (#865 I.8).
 *
 * <p>We read {@code paymentStatus} off the {@code PlayerEventRegistration}
 * row rather than joining through the {@code payments} table — the
 * denormalised column is the authoritative status and avoids an extra join.
 * If no registration is found, this rule returns empty (duplicate detection
 * is {@code DuplicateRegistrationRule}'s responsibility).
 *
 * <p>Per-event override (#885 H.11): when the {@code REQUIRE_PAYMENT} rule is
 * explicitly disabled for this event via {@code EventEligibilityConfig}, this
 * rule is a no-op. Defaults still apply when no override is configured.
 */
@Component
@RequiredArgsConstructor
public class PaymentStatusRule implements EligibilityRule {

    private final PlayerEventRegistrationRepository registrationRepository;
    private final EventEligibilityConfigService configService;

    @Override
    public Optional<EligibilityReason> evaluate(EligibilityContext ctx) {
        if (ctx.player() == null || ctx.event() == null) {
            return Optional.empty();
        }
        // Per-event override: allow coordinators to disable the check entirely
        // for a specific event (e.g. free clinic, sponsor-covered registration).
        if (!configService.isEnabled(ctx.event().getId(), EligibilityRuleType.REQUIRE_PAYMENT)) {
            return Optional.empty();
        }
        return registrationRepository
                .findByPlayer_IdAndEvent_Id(ctx.player().getId(), ctx.event().getId())
                .filter(reg -> !"COMPLETED".equals(reg.getPaymentStatus()))
                .map(reg -> EligibilityReason.PAYMENT_OUTSTANDING);
    }
}
