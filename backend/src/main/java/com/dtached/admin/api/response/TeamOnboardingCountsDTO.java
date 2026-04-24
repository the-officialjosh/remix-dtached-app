package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

/**
 * Team onboarding pipeline counters (K.3, issue #821).
 *
 * <p>Status buckets reflect the {@code TeamOnboardingRequest#status} values
 * written by {@code TeamOnboardingService}: APPLIED, APPROVED, REJECTED.
 */
@Data
@Builder
public class TeamOnboardingCountsDTO {
    private long applied;
    private long approved;
    private long rejected;
    private long total;
}
