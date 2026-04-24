package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.PlayerGameStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link PlayerGameStat}.
 *
 * <p>Soft-deleted rows are filtered automatically via the {@code @SQLRestriction}
 * on the superclass.
 *
 * <p>References issue #746 — Tournament v2 E.2.
 */
@Repository
public interface PlayerGameStatRepository extends JpaRepository<PlayerGameStat, Long> {

    @Query("""
            SELECT s FROM PlayerGameStat s
            JOIN FETCH s.player
            JOIN FETCH s.statDefinition
            WHERE s.game.id = :gameId
            ORDER BY s.createdAt ASC
            """)
    List<PlayerGameStat> findByGameIdHydrated(@Param("gameId") Long gameId);

    @Query("""
            SELECT s FROM PlayerGameStat s
            JOIN FETCH s.player
            JOIN FETCH s.statDefinition
            WHERE s.game.id = :gameId AND s.player.id = :playerId
            ORDER BY s.createdAt ASC
            """)
    List<PlayerGameStat> findByGameIdAndPlayerIdHydrated(
            @Param("gameId") Long gameId,
            @Param("playerId") Long playerId);

    /**
     * Aggregated totals for a single event: one row per (player_id,
     * stat_definition_id) with the sum of recorded values. Feeds the stat
     * leaders endpoint (E.8) without streaming every raw stat row through the
     * JVM.
     */
    @Query("""
            SELECT s.player.id,
                   s.statDefinition.id,
                   SUM(s.value)
              FROM PlayerGameStat s
             WHERE s.game.event.id = :eventId
             GROUP BY s.player.id, s.statDefinition.id
            """)
    List<Object[]> sumByEvent(@Param("eventId") Long eventId);

    /**
     * Aggregated totals across ALL games for a single player: one row per
     * stat_definition with (statDefinitionId, statLabel, total). Feeds the
     * public player profile stats section (D.10 / #785).
     *
     * <p>Returns at most one row per stat definition — no JOIN FETCH needed
     * because we project scalar columns only (no entity associations in the
     * SELECT list).
     */
    @Query("""
            SELECT s.statDefinition.id,
                   s.statDefinition.label,
                   SUM(s.value)
              FROM PlayerGameStat s
             WHERE s.player.id = :playerId
             GROUP BY s.statDefinition.id, s.statDefinition.label
             ORDER BY s.statDefinition.id ASC
            """)
    List<Object[]> sumByPlayer(@Param("playerId") Long playerId);

    /**
     * Count of distinct games in which the player recorded at least one stat.
     * Used to populate the "games played" entry on the public profile (D.10 / #785).
     */
    @Query("""
            SELECT COUNT(DISTINCT s.game.id)
              FROM PlayerGameStat s
             WHERE s.player.id = :playerId
            """)
    long countDistinctGamesByPlayerId(@Param("playerId") Long playerId);
}
