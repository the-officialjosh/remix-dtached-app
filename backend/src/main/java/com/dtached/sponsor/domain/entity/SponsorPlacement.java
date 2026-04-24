package com.dtached.sponsor.domain.entity;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.sponsor.domain.enums.SponsorSlot;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Binding between a {@link Sponsor} and a {@link TournamentEvent} in a
 * specific {@link SponsorSlot}. Optional active-date window lets admins
 * schedule sponsor rotations. Click count surfaces via J.7 (#857);
 * additional composite indexes land in J.8 (#864).
 *
 * <p>{@code updated_at} is maintained by Hibernate via {@link UpdateTimestamp}.
 */
@Entity
@Table(name = "sponsor_placement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@SQLRestriction("deleted_at IS NULL")
public class SponsorPlacement extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sponsor_id", nullable = false)
    private Sponsor sponsor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Enumerated(EnumType.STRING)
    @Column(name = "slot", nullable = false, length = 64)
    private SponsorSlot slot;

    @Column(name = "active_from")
    private LocalDateTime activeFrom;

    @Column(name = "active_to")
    private LocalDateTime activeTo;

    @Column(name = "click_count", nullable = false)
    @Builder.Default
    private long clickCount = 0L;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
