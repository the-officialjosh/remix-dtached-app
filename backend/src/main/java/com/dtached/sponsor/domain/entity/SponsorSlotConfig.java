package com.dtached.sponsor.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Per-slot global configuration row capping how many concurrent
 * {@link SponsorPlacement} rows the system will surface in a slot.
 *
 * <p>Enforced server-side in
 * {@link com.dtached.sponsor.application.service.SponsorPlacementService#create}
 * at placement creation time — see J.5 (#842). One row per
 * {@link SponsorSlot}; uniqueness is enforced at the DB layer
 * (V120 migration).
 *
 * <p>Not soft-deletable: the slot enum is closed and rows are seeded once
 * by V120 and only ever {@code UPDATE}d. Extends {@link BaseEntity} for
 * the synthetic id and {@code created_at}.
 */
@Entity
@Table(name = "sponsor_slot_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class SponsorSlotConfig extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "slot", nullable = false, length = 64, unique = true)
    private SponsorSlot slot;

    @Column(name = "max_placements", nullable = false)
    private Integer maxPlacements;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
