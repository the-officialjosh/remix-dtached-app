package com.dtached.ranking.domain.entity;

import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

/**
 * One subject's (player or team) ranking entry within a RankingSnapshot.
 * Each entry records the subject's rank, score, and optional JSONB explanation
 * (e.g., "based on 5 games, 45 passing TDs + 3 rushing TDs", etc.).
 *
 * <p>Soft references via subject_id (no foreign key) because players and teams
 * live in different tables and not all subjects are valid in all scopes.
 *
 * <p>Extends {@link BaseEntity} — no soft delete (ranking entries are immutable).
 * Deleted via CASCADE when the parent snapshot is deleted.
 *
 * <p>References issue #743 — Tournament v2 F.1.
 */
@Entity
@Table(name = "ranking_entry")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class RankingEntry extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private RankingSnapshot snapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 16)
    private RankingSubjectType subjectType;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(name = "rank", nullable = false)
    private Integer rank;

    @Column(name = "score", nullable = false, precision = 10, scale = 2)
    private BigDecimal score;

    @Column(name = "explanation_json", columnDefinition = "TEXT")
    @JdbcTypeCode(SqlTypes.JSON)
    private String explanationJson;
}
