package com.dtached.admin.api.response;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * Admin dashboard counter bucket.
 *
 * <p>Extends {@link BaseDashboardDTO} with admin-only counters
 * (pendingTeams, freeAgents, activeGames, pendingCoachApps, totalEvents).
 * JSON field names preserved — frontend contract stable.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@SuperBuilder
@NoArgsConstructor
public class DashboardStatsDTO extends BaseDashboardDTO {
    private long pendingTeams;
    private long freeAgents;
    private long activeGames;
    private long pendingCoachApps;
    private long totalEvents;
    private long pendingUniformRequests;
}
