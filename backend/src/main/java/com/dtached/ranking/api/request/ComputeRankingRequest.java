package com.dtached.ranking.api.request;

import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.ranking.domain.enums.RankingScopeType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Body for {@code POST /api/admin/rankings/(teams|players)/compute}.
 *
 * <p>{@code scopeRef} is the canonical identifier for the scope — for
 * {@link RankingScopeType#EVENT} it's the event id as a string, for
 * {@link RankingScopeType#DIVISION} it's the division id, and for
 * {@link RankingScopeType#SEASON} / {@link RankingScopeType#SPORT_FORMAT}
 * it's a sentinel like {@code "ALL"} since the season number lives in its
 * own column. Storing it as a string lets us extend scopes (region, city,
 * coach) without a schema change.
 *
 * <p>Plan F.4 (issue #759): {@code division} and {@code statCode} are the
 * filter parameters that constrain a player-rankings compute; for team
 * rankings only {@code division} applies.
 */
@Data
public class ComputeRankingRequest {
    @NotNull
    private RankingScopeType scopeType;

    @NotNull
    @Size(max = 128)
    private String scopeRef;

    /** Season identifier (e.g. {@code 2026}); nullable for non-seasonal scopes. */
    private Integer season;

    /** Tournament sport format constraint; nullable for cross-format scopes. */
    private StatSportFormat sportFormat;

    /** Optional division id constraint (F.4). */
    private Long divisionId;

    /** Optional stat-definition code constraint, only meaningful for player rankings (F.4). */
    @Size(max = 64)
    private String statCode;
}
