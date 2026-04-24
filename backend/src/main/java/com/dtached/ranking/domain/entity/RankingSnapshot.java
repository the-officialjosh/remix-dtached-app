package com.dtached.ranking.domain.entity;

import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Immutable ranking snapshot keyed by scope (season / event / division / sport format)
 * plus computed timestamp. Each snapshot contains one or more RankingEntry rows,
 * each representing one ranked subject (player or team) with a rank, score, and
 * optional JSONB explanation.
 *
 * <p>Snapshots are created by the ranking compute service (F.2) and queried by the
 * ranking service (F.3) to return leaderboards. They are never updated; new rankings
 * supersede old ones via computed_at ordering.
 *
 * <p>extends {@link BaseEntity} — no soft delete (rankings are immutable snapshots).
 *
 * <p>References issue #743 — Tournament v2 F.1.
 */
@Entity
@Table(name = "ranking_snapshot")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class RankingSnapshot extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private RankingScopeType scopeType;

    @Column(name = "scope_ref", nullable = false, length = 128)
    private String scopeRef;

    @Column(name = "season")
    private Integer season;

    @Enumerated(EnumType.STRING)
    @Column(name = "sport_format", length = 32)
    private StatSportFormat sportFormat;

    @Column(name = "computed_at", nullable = false)
    private LocalDateTime computedAt;

    @OneToMany(mappedBy = "snapshot", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<RankingEntry> entries = new ArrayList<>();
}
