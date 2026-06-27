package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GameRepository extends JpaRepository<Game, Long> {

    /**
     * Preemptive uniqueness probe for the admin PATCH flow (A.9 / #731).
     *
     * <p>The Flyway partial unique index {@code ux_games_event_round_number}
     * is the backstop, but surfacing a clean 409 before the INSERT gives
     * the admin UI a friendlier error. Soft-deleted rows are filtered
     * automatically by the {@code @SQLRestriction} on {@link Game}.
     */
    Optional<Game> findByEventIdAndRoundLabelAndGameNumber(
            Long eventId, String roundLabel, Integer gameNumber);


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

    /** True if the event has any game — used to pick the standings-relevant event (#970). */
    boolean existsByEventId(Long eventId);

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

    /**
     * Finds all non-terminal (active) games for a given event on a specific field.
     *
     * <p>Used by {@code ScheduleConflictService} to detect overlapping scheduled windows.
     * Terminal statuses — {@code FINAL}, {@code CANCELLED}, {@code FORFEIT}, {@code NO_CONTEST}
     * — are excluded because they cannot conflict with new bookings. Soft-deleted games are
     * filtered automatically by the {@code @SQLRestriction("deleted_at IS NULL")} on
     * {@link Game}.
     *
     * @param eventId the event whose games we search
     * @param fieldId the field to filter by
     * @param excludeGameId a game id to exclude (nullable) — used when checking a candidate
     *                      update against all <em>other</em> games on the field
     */
    @Query("""
            SELECT g FROM Game g
            WHERE g.event.id = :eventId
              AND g.fieldEntity.id = :fieldId
              AND g.startTime IS NOT NULL
              AND UPPER(g.status) NOT IN ('FINAL','CANCELLED','FORFEIT','NO_CONTEST')
              AND (:excludeGameId IS NULL OR g.id <> :excludeGameId)
            """)
    List<Game> findNonTerminalByEventAndField(@Param("eventId") Long eventId,
                                               @Param("fieldId") Long fieldId,
                                               @Param("excludeGameId") Long excludeGameId);

    /**
     * Finds all non-terminal games across all fields for an event.
     *
     * <p>Used by {@code ScheduleConflictService.findConflictsForEvent} for a one-pass
     * conflict scan grouped in memory by field.
     */
    @Query("""
            SELECT g FROM Game g
            WHERE g.event.id = :eventId
              AND g.fieldEntity IS NOT NULL
              AND g.startTime IS NOT NULL
              AND UPPER(g.status) NOT IN ('FINAL','CANCELLED','FORFEIT','NO_CONTEST')
            """)
    List<Game> findNonTerminalByEvent(@Param("eventId") Long eventId);

    /**
     * Aggregates game scheduling counts grouped by event.
     *
     * <p>Returns rows of {@code {eventId, eventName, totalGames, scheduledGames}}.
     * A game counts as scheduled when its {@code startTime} is populated and its
     * {@code status} is not {@code 'postponed'} or {@code 'cancelled'}.
     * Soft-deleted games are automatically excluded by the
     * {@code @SQLRestriction("deleted_at IS NULL")} on {@link Game}.
     *
     * <p>The {@code ORDER BY} expression places named-event buckets first (null
     * event last), then sorts by {@code event.id}.
     */
    @Query("""
            SELECT e.id, e.name,
                   COUNT(g),
                   SUM(CASE WHEN g.startTime IS NOT NULL
                                 AND g.status NOT IN ('postponed','cancelled')
                            THEN 1 ELSE 0 END)
            FROM Game g
            LEFT JOIN g.event e
            GROUP BY e.id, e.name
            ORDER BY CASE WHEN e.id IS NULL THEN 1 ELSE 0 END, e.id
            """)
    List<Object[]> scheduleCompletionByEvent();

    /**
     * Aggregates game status counts grouped by event.
     *
     * <p>Returns rows of
     * {@code {eventId, eventName, total, liveCount, finalCount, postponed, cancelled, scheduled}}.
     * A {@code LEFT JOIN} on {@code g.event} is used so that games not linked
     * to any event are included in a null-event bucket.
     * Status string comparison uses {@code UPPER(...)} to normalise the
     * mixed case produced by two different code paths: the {@code Game} entity
     * defaults to lowercase {@code "scheduled"} at creation time, while
     * {@code GameStatusTransitionService} writes uppercase enum names.
     * Soft-deleted games are automatically excluded by the
     * {@code @SQLRestriction("deleted_at IS NULL")} on {@link Game}.
     *
     * <p>The {@code ORDER BY} expression places named-event buckets first
     * (null event last), then sorts by {@code event.id}.
     */
    @Query("""
            SELECT e.id, e.name,
                   COUNT(g),
                   SUM(CASE WHEN UPPER(g.status) IN ('LIVE','HALFTIME') THEN 1 ELSE 0 END),
                   SUM(CASE WHEN UPPER(g.status) IN ('FINAL','FORFEIT','NO_CONTEST') THEN 1 ELSE 0 END),
                   SUM(CASE WHEN UPPER(g.status) = 'POSTPONED' THEN 1 ELSE 0 END),
                   SUM(CASE WHEN UPPER(g.status) = 'CANCELLED' THEN 1 ELSE 0 END),
                   SUM(CASE WHEN UPPER(g.status) = 'SCHEDULED' THEN 1 ELSE 0 END)
            FROM Game g
            LEFT JOIN g.event e
            GROUP BY e.id, e.name
            ORDER BY CASE WHEN e.id IS NULL THEN 1 ELSE 0 END, e.id
            """)
    List<Object[]> gameStatusCountsByEvent();

    /**
     * Finds all terminal (FINAL or FORFEIT) games between two specific teams
     * within an event. Used by StandingsService.computeSeeds to resolve the
     * {@code HEAD_TO_HEAD} tiebreaker for a tied pair. Issue #740.
     */
    @Query("""
            SELECT g FROM Game g
            LEFT JOIN FETCH g.homeTeam
            LEFT JOIN FETCH g.awayTeam
            WHERE g.event.id = :eventId
              AND UPPER(g.status) IN ('FINAL','FORFEIT')
              AND (
                   (g.homeTeam.id = :teamA AND g.awayTeam.id = :teamB)
                OR (g.homeTeam.id = :teamB AND g.awayTeam.id = :teamA)
              )
            """)
    List<Game> findHeadToHeadByEventAndTeams(@Param("eventId") Long eventId,
                                              @Param("teamA") Long teamA,
                                              @Param("teamB") Long teamB);
}
