package com.dtached.admin.api.response;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Staff dashboard counter bucket.
 *
 * <p>Extends {@link BaseDashboardDTO} with {@code totalGames} — staff
 * dashboard wants a lifetime game count rather than the admin's
 * {@code activeGames} live-only counter, so the two remain distinct
 * shapes but share the four common counters.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
public class StaffDashboardDTO extends BaseDashboardDTO {
    private long totalGames;
}
