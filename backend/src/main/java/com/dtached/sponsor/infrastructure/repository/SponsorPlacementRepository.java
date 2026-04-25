package com.dtached.sponsor.infrastructure.repository;

import com.dtached.sponsor.domain.entity.SponsorPlacement;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SponsorPlacementRepository extends JpaRepository<SponsorPlacement, Long> {

    /**
     * All placements for a given event with the sponsor eagerly loaded, so
     * admin listings can render sponsor name/logo without N+1 follow-up
     * queries. No active-date filtering — the admin listing wants to see
     * every placement including the not-yet-active and expired ones.
     */
    @Query("SELECT sp FROM SponsorPlacement sp " +
           "JOIN FETCH sp.sponsor s " +
           "WHERE sp.event.id = :eventId")
    List<SponsorPlacement> findByEventIdWithSponsor(@Param("eventId") Long eventId);

    /**
     * Public-facing variant: only placements whose active window contains
     * {@code now} AND whose sponsor is marked active. Null bounds on
     * {@code activeFrom} / {@code activeTo} mean "unbounded on that side".
     * A disabled sponsor should never render publicly even if its placement
     * window is live, so {@code sponsor.isActive} is filtered here too —
     * keeping the gate SQL-side rather than in the service stream.
     */
    @Query("SELECT sp FROM SponsorPlacement sp " +
           "JOIN FETCH sp.sponsor s " +
           "WHERE sp.event.id = :eventId " +
           "AND s.isActive = true " +
           "AND (sp.activeFrom IS NULL OR sp.activeFrom <= :now) " +
           "AND (sp.activeTo IS NULL OR sp.activeTo >= :now)")
    List<SponsorPlacement> findActiveByEventIdWithSponsor(@Param("eventId") Long eventId,
                                                          @Param("now") LocalDateTime now);

    /**
     * Atomic single-statement increment of {@code click_count}. Used by J.7
     * click tracking — select-then-save would race under concurrent clicks
     * and lose increments. Caller must be inside a transaction (the service
     * method is {@code @Transactional}).
     */
    @Modifying
    @Query("UPDATE SponsorPlacement sp SET sp.clickCount = sp.clickCount + 1 WHERE sp.id = :id")
    int incrementClickCount(@Param("id") Long id);

    /**
     * Count of non-soft-deleted placements for a given (event, slot) pair.
     * Used by J.5 (#842) to enforce the per-slot max set in
     * {@link com.dtached.sponsor.domain.entity.SponsorSlotConfig}.
     * Soft-deleted rows are filtered transparently by the entity-level
     * {@code @SQLRestriction}.
     */
    long countByEventIdAndSlot(Long eventId, SponsorSlot slot);
}
