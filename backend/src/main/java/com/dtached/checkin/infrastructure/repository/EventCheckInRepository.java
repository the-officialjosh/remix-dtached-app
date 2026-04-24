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
}
