package com.dtached.sponsor.infrastructure.repository;

import com.dtached.sponsor.domain.entity.SponsorSlotConfig;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for the per-slot config rows. The (slot) column carries a
 * {@code UNIQUE} constraint so {@link #findBySlot} returns at most one row.
 */
@Repository
public interface SponsorSlotConfigRepository extends JpaRepository<SponsorSlotConfig, Long> {
    Optional<SponsorSlotConfig> findBySlot(SponsorSlot slot);
}
