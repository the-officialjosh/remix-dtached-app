package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Persists one team's cumulative standings record within an event (and
 * optionally a division).  Recomputed by
 * {@code StandingsService.recomputeForEvent()} on every FINAL or FORFEIT
 * game-status transition.
 *
 * <p>Soft-delete semantics (deleted_at, @SQLRestriction) are inherited from
 * {@link SoftDeletableEntity}.  The unique-active constraint lives in the
 * {@code idx_standings_entry_uniq} partial index in V87.
 *
 * <p>Issue #736 — Tournament v2 B.1.
 */
@Entity
@Table(name = "standings_entry")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class StandingsEntry extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id")
    private EventDivision division;

    // --- Record ---

    @Column(nullable = false)
    @Builder.Default
    private Integer gp = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer w = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer l = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer t = 0;

    // --- Scoring ---

    @Column(nullable = false)
    @Builder.Default
    private Integer pf = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer pa = 0;

    @Column(nullable = false)
    @Builder.Default
    private Integer pd = 0;

    // --- Points / ranking ---

    @Column(nullable = false)
    @Builder.Default
    private Integer pts = 0;

    @Column(name = "win_pct", nullable = false, precision = 5, scale = 4)
    @Builder.Default
    private java.math.BigDecimal winPct = java.math.BigDecimal.ZERO;

    // --- Seeding (managed separately; never overwritten by recompute) ---

    @Column
    private Integer seed;

    @Column(name = "manual_seed_override", nullable = false)
    @Builder.Default
    private Boolean manualSeedOverride = false;

    // --- Audit ---

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
