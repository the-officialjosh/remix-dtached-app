package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GameRepository extends JpaRepository<Game, Long> {

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByType(String type);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByStatus(String status);

    long countByStatus(String status);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByTypeAndStatus(String type, String status);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event", "division", "fieldEntity"})
    List<Game> findByHomeTeamIdOrAwayTeamId(Long homeTeamId, Long awayTeamId);

    List<Game> findByEventId(Long eventId);

    /**
     * Loads all FINAL and FORFEIT games for an event, with teams and division
     * eagerly fetched.  Used by {@code StandingsService.recomputeForEvent()}.
     * Soft-deleted games are automatically excluded by the
     * {@code @SQLRestriction("deleted_at IS NULL")} on {@link Game}.
     */
    @Query("""
            SELECT g FROM Game g
            LEFT JOIN FETCH g.homeTeam
            LEFT JOIN FETCH g.awayTeam
            LEFT JOIN FETCH g.division
            WHERE g.event.id = :eventId
              AND UPPER(g.status) IN ('FINAL', 'FORFEIT')
            """)
    List<Game> findFinalAndForfeitByEventId(@Param("eventId") Long eventId);
}
