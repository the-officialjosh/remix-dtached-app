package com.dtached.admin.api.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Shared counters emitted by both admin and staff dashboard overviews.
 *
 * <p>{@link DashboardStatsDTO} (admin) and {@link StaffDashboardDTO}
 * (staff) both need the same four counters; consolidating them here
 * drops the duplicate field declarations. Derivatives extend via
 * {@code @SuperBuilder} and add their own view-specific fields.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class BaseDashboardDTO {
    private long totalUsers;
    private long totalTeams;
    private long totalPlayers;
    private long unverifiedPlayers;
}
