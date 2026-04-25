package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.TeamGameStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link TeamGameStat}. Soft-deleted rows are filtered
 * automatically by the SQLRestriction on the SoftDeletableEntity superclass.
 *
 * <p>References issue #752 — Tournament v2 E.3.
 */
@Repository
public interface TeamGameStatRepository extends JpaRepository<TeamGameStat, Long> {

    @Query("""
            SELECT t FROM TeamGameStat t
            JOIN FETCH t.team
            JOIN FETCH t.statDefinition
            WHERE t.game.id = :gameId
            ORDER BY t.team.id, t.statDefinition.id
            """)
    List<TeamGameStat> findByGameIdHydrated(@Param("gameId") Long gameId);

    @Query("""
            SELECT t FROM TeamGameStat t
            JOIN FETCH t.statDefinition
            WHERE t.game.id = :gameId AND t.team.id = :teamId
            ORDER BY t.statDefinition.id
            """)
    List<TeamGameStat> findByGameIdAndTeamId(
            @Param("gameId") Long gameId, @Param("teamId") Long teamId);

    /**
     * Aggregated team totals across an entire event, one row per
     * (team_id, stat_definition_id) with the SUM of stored game values.
     * Backs the public team-leaderboard query (E.4 / #758, type=TEAM).
     */
    @Query("""
            SELECT t.team.id,
                   t.statDefinition.id,
                   SUM(t.value)
              FROM TeamGameStat t
             WHERE t.game.event.id = :eventId
               AND t.statDefinition.code = :statCode
             GROUP BY t.team.id, t.statDefinition.id
             ORDER BY SUM(t.value) DESC
            """)
    List<Object[]> sumByEventAndStatCode(
            @Param("eventId") Long eventId, @Param("statCode") String statCode);

    /**
     * Hard-delete every rollup row for a game. Used by the recalc pipeline
     * which then re-inserts the freshly aggregated rows. Bulk delete bypasses
     * the soft-delete dance because rollup rows have no audit value — they
     * are always derivable from {@code player_game_stat}.
     */
    @Modifying
    @Query("DELETE FROM TeamGameStat t WHERE t.game.id = :gameId")
    int deleteByGameId(@Param("gameId") Long gameId);
}
