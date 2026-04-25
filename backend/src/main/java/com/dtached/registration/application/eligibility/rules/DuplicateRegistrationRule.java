package com.dtached.registration.application.eligibility.rules;

import com.dtached.registration.application.eligibility.EligibilityContext;
import com.dtached.registration.application.eligibility.EligibilityReason;
import com.dtached.registration.application.eligibility.EligibilityRule;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * A player may only have one {@code PlayerEventRegistration} per event
 * (#881 H.10).
 */
@Component
@RequiredArgsConstructor
public class DuplicateRegistrationRule implements EligibilityRule {

    private final PlayerEventRegistrationRepository registrationRepository;

    @Override
    public Optional<EligibilityReason> evaluate(EligibilityContext ctx) {
        if (ctx.player() == null || ctx.event() == null) {
            return Optional.empty();
        }
        boolean exists = registrationRepository.existsByPlayer_IdAndEvent_Id(
                ctx.player().getId(), ctx.event().getId());
        return exists ? Optional.of(EligibilityReason.DUPLICATE_REGISTRATION) : Optional.empty();
    }
}
