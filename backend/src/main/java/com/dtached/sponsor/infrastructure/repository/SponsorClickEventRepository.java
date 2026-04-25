package com.dtached.sponsor.infrastructure.repository;

import com.dtached.sponsor.domain.entity.SponsorClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Reads/writes the per-click history table introduced for J.7 (#857).
 * The hot path is a single insert; the only read query is a placement-scoped
 * COUNT used by analytics surfaces and slice tests.
 */
@Repository
public interface SponsorClickEventRepository extends JpaRepository<SponsorClickEvent, Long> {

    /**
     * Total recorded click rows for a placement. Cross-checked against the
     * aggregated {@code SponsorPlacement.clickCount} counter — the two should
     * agree under normal operation but the row-level table is the source of
     * truth for analytics.
     */
    @Query("SELECT COUNT(c) FROM SponsorClickEvent c WHERE c.sponsorPlacementId = :id")
    long countByPlacementId(@Param("id") Long id);
}
