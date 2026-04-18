package com.dtached.admin.api.response;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the Dashboard DTO hierarchy introduced by #196:
 * BaseDashboardDTO holds the 4 fields both admin and staff overviews
 * share (totalUsers, totalTeams, totalPlayers, unverifiedPlayers). The
 * concrete derivatives add their own game-counter + any admin-only
 * counters via {@code @SuperBuilder}.
 */
class DashboardStatsTest {

    @Test
    void dashboardStatsDTO_carriesBaseAndAdminFields() {
        DashboardStatsDTO dto = DashboardStatsDTO.builder()
                .totalUsers(100L)
                .totalTeams(10L)
                .totalPlayers(200L)
                .unverifiedPlayers(5L)
                .pendingTeams(2L)
                .freeAgents(40L)
                .activeGames(3L)
                .pendingCoachApps(1L)
                .totalEvents(8L)
                .build();

        // base
        assertEquals(100L, dto.getTotalUsers());
        assertEquals(10L, dto.getTotalTeams());
        assertEquals(200L, dto.getTotalPlayers());
        assertEquals(5L, dto.getUnverifiedPlayers());
        // admin-specific
        assertEquals(2L, dto.getPendingTeams());
        assertEquals(40L, dto.getFreeAgents());
        assertEquals(3L, dto.getActiveGames());
        assertEquals(1L, dto.getPendingCoachApps());
        assertEquals(8L, dto.getTotalEvents());
    }

    @Test
    void dashboardStatsDTO_extendsBaseDashboardDTO() {
        DashboardStatsDTO dto = DashboardStatsDTO.builder().totalUsers(1L).build();
        assertTrue(dto instanceof BaseDashboardDTO,
                "DashboardStatsDTO should extend BaseDashboardDTO for field-reuse");
    }

    @Test
    void staffDashboardDTO_extendsBaseDashboardDTO() {
        StaffDashboardDTO dto = StaffDashboardDTO.builder().totalUsers(1L).build();
        assertTrue(dto instanceof BaseDashboardDTO,
                "StaffDashboardDTO should extend BaseDashboardDTO for field-reuse");
    }

    @Test
    void staffDashboardDTO_carriesBaseAndTotalGames() {
        StaffDashboardDTO dto = StaffDashboardDTO.builder()
                .totalUsers(50L)
                .totalTeams(8L)
                .totalPlayers(150L)
                .unverifiedPlayers(3L)
                .totalGames(42L)
                .build();

        assertEquals(50L, dto.getTotalUsers());
        assertEquals(8L, dto.getTotalTeams());
        assertEquals(150L, dto.getTotalPlayers());
        assertEquals(3L, dto.getUnverifiedPlayers());
        assertEquals(42L, dto.getTotalGames());
    }
}
