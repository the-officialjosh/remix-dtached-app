package com.dtached.sponsor.infrastructure.repository;

import com.dtached.sponsor.domain.entity.SponsorPlacement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SponsorPlacementRepository extends JpaRepository<SponsorPlacement, Long> {

    /**
     * All placements for a given event with the sponsor eagerly loaded, so
     * admin listings can render sponsor name/logo without N+1 follow-up
     * queries. Active-date window filtering is intentionally deferred to
     * J.6 — the admin listing wants to see every placement including the
     * not-yet-active and expired ones.
     */
    @Query("SELECT sp FROM SponsorPlacement sp " +
           "JOIN FETCH sp.sponsor s " +
           "WHERE sp.event.id = :eventId")
    List<SponsorPlacement> findByEventIdWithSponsor(@Param("eventId") Long eventId);
}
