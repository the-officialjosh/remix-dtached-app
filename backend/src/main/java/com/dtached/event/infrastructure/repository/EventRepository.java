package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.TournamentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<TournamentEvent, Long> {
    List<TournamentEvent> findByStatusOrderByStartDateAsc(String status);
    List<TournamentEvent> findAllByOrderByStartDateDesc();

    /**
     * Published events ordered by {@code startDate DESC} — used by the public
     * standings fallback "most recently active published event" when no event
     * id is supplied. Derived method, no custom JPQL needed.
     */
    List<TournamentEvent> findByStatusOrderByStartDateDesc(String status);

    Optional<TournamentEvent> findBySlug(String slug);

    @Query("SELECT e FROM TournamentEvent e WHERE e.status = 'PUBLISHED' AND e.registrationDeadline BETWEEN :now AND :deadline")
    List<TournamentEvent> findWithUpcomingDeadline(@Param("now") LocalDate now, @Param("deadline") LocalDate deadline);

    /**
     * Count of non-archived events for the admin overview KPI tile.
     * Archived events should not contribute to the headline "Events" total.
     * Soft-deleted rows are excluded automatically by the class-level
     * {@code @SQLRestriction("deleted_at IS NULL")} on {@code SoftDeletableEntity}.
     */
    @Query("SELECT COUNT(e) FROM TournamentEvent e WHERE e.status <> 'ARCHIVED'")
    long countNonArchivedEvents();
}
