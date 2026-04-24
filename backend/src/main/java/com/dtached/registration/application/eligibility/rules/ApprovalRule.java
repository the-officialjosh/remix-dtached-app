package com.dtached.registration.application.eligibility.rules;

import com.dtached.registration.application.eligibility.EligibilityContext;
import com.dtached.registration.application.eligibility.EligibilityReason;
import com.dtached.registration.application.eligibility.EligibilityRule;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Only {@code PUBLISHED} events accept registrations (#881 H.10).
 */
@Component
public class ApprovalRule implements EligibilityRule {

    @Override
    public Optional<EligibilityReason> evaluate(EligibilityContext ctx) {
        if (ctx.event() == null) {
            return Optional.of(EligibilityReason.EVENT_NOT_FOUND);
        }
        if (!"PUBLISHED".equals(ctx.event().getStatus())) {
            return Optional.of(EligibilityReason.EVENT_NOT_PUBLISHED);
        }
        return Optional.empty();
    }
}
