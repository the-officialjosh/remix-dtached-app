package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * One row in a division's public standings table.
 *
 * <p>Rank is computed server-side (dense rank 1,2,2,4) after sorting by
 * {@code tournamentPoints DESC, pointsDifferential DESC, winPct DESC,
 * teamName ASC}. Issue #748 — Tournament v2 B.5.
 */
@Data
@Builder
public class StandingsRowDTO {
    private int rank;
    private Long teamId;
    private String teamName;
    private Integer wins;
    private Integer losses;
    private Integer ties;
    private Integer gamesPlayed;
    private Integer pointsFor;
    private Integer pointsAgainst;
    private Integer pointsDifferential;
    private Integer tournamentPoints;
    private BigDecimal winPct;
    private Integer seed;
    private Boolean manualSeedOverride;
}
