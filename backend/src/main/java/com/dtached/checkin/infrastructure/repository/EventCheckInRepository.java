package com.dtached.checkin.infrastructure.repository;

import com.dtached.checkin.domain.entity.CheckInStatus;
import com.dtached.checkin.domain.entity.EventCheckIn;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link EventCheckIn}. Soft-deleted rows are filtered by the
 * class-level {@code @SQLRestriction} on the entity.
 */
@Repository
public interface EventCheckInRepository extends JpaRepository<EventCheckIn, Long> {

    Optional<EventCheckIn> findByEventIdAndPlayerId(Long eventId, Long playerId);

    Page<EventCheckIn> findByEventIdAndStatus(Long eventId, CheckInStatus status, Pageable pageable);

    Page<EventCheckIn> findByEventId(Long eventId, Pageable pageable);

    long countByEventIdAndStatus(Long eventId, CheckInStatus status);

    /**
     * Grouped counts for the admin check-in dashboard (H.9). Rolls up the table
     * by (team, division, status) so the UI can render a per-team or per-division
     * progress view with a single query.
     */
    @Query("SELECT e.teamId as teamId, e.divisionId as divisionId, e.status as status, COUNT(e) as count " +
            "FROM EventCheckIn e WHERE e.eventId = :eventId GROUP BY e.teamId, e.divisionId, e.status")
    List<CheckInStatusCount> countByEventGroupedByTeamDivisionStatus(@Param("eventId") Long eventId);

    /**
     * JPA projection for {@link #countByEventGroupedByTeamDivisionStatus}.
     */
    interface CheckInStatusCount {
        Long getTeamId();
        Long getDivisionId();
        CheckInStatus getStatus();
        Long getCount();
    }

    /**
     * Per-event aggregate of {@code event_check_in} rows for the admin operations
     * overview (K.8, issue #852). Returns rows of
     * {@code [eventId, eventName, expectedCount, checkedInCount]}.
     *
     * <p>{@code expectedCount} is the row count for the event — see
     * {@code CheckInProgressDTO} class Javadoc for why "expected" is interpreted
     * as "rows the operator has touched" rather than "registered roster". A
     * native query joins {@code event_check_in} → {@code tournament_events} so
     * the projection includes the human-readable {@code eventName} without
     * forcing the checkin module to import {@code TournamentEvent} (the entity
     * stores {@code event_id} as a plain {@code Long} on purpose — see
     * {@link EventCheckIn} class Javadoc).
     *
     * <p>{@code event_id} is {@code NOT NULL} in the schema, so a {@code LEFT JOIN}
     * is structurally equivalent to an {@code INNER JOIN} here; the {@code LEFT JOIN}
     * + null-last ordering is retained for symmetry with the other K-group
     * widgets (K.5/K.7/K.9), each of which can produce a real null-event bucket.
     *
     * <p>Soft-deleted check-in rows are filtered with
     * {@code WHERE deleted_at IS NULL}, matching the entity-level
     * {@link org.hibernate.annotations.SQLRestriction} — native SQL bypasses
     * Hibernate's filter so the predicate is restated explicitly.
     */
    @Query(value = """
        SELECT e.id                                          AS eventId,
               e.name                                        AS eventName,
               COUNT(c.id)                                   AS expectedCount,
               SUM(CASE WHEN c.status = 'CHECKED_IN' THEN 1 ELSE 0 END) AS checkedInCount
          FROM event_check_in c
          LEFT JOIN tournament_events e ON e.id = c.event_id
         WHERE c.deleted_at IS NULL
         GROUP BY e.id, e.name
         ORDER BY CASE WHEN e.id IS NULL THEN 1 ELSE 0 END, e.id
    """, nativeQuery = true)
    List<Object[]> checkInProgressByEvent();
}
