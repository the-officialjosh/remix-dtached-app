package com.dtached.dtached.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class StaffDashboardDTO {
    private long totalUsers;
    private long totalTeams;
    private long totalPlayers;
    private long totalGames;
    private long unverifiedPlayers;
}
