package com.dtached.registration.application.eligibility;

import java.util.Optional;

/**
 * A single registration-eligibility check (#881 H.10).
 *
 * <p>Implementations return {@code Optional.empty()} when the rule is
 * satisfied and an {@link EligibilityReason} when it is not. Rules are
 * stateless and side-effect free; new rules are added by implementing
 * this interface and registering the bean — {@code EligibilityService}
 * discovers them via Spring's {@code List<EligibilityRule>} injection.</p>
 */
public interface EligibilityRule {

    Optional<EligibilityReason> evaluate(EligibilityContext ctx);
}
