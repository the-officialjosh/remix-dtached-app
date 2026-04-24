package com.dtached.registration.application.eligibility;

import java.util.List;

/**
 * Output of {@link EligibilityService#check(Long, Long)} (#881 H.10).
 *
 * <p>{@code approved} is {@code true} iff {@code reasons} is empty. Callers
 * that want to display "this is why you can't register" should iterate
 * {@code reasons} rather than branching on a single code — the service can
 * surface multiple blockers in one call.</p>
 */
public record EligibilityResult(boolean approved, List<EligibilityReason> reasons) {

    public static EligibilityResult ok() {
        return new EligibilityResult(true, List.of());
    }

    public static EligibilityResult denied(List<EligibilityReason> reasons) {
        return new EligibilityResult(false, List.copyOf(reasons));
    }
}
