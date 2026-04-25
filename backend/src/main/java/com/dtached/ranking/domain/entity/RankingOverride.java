package com.dtached.ranking.domain.entity;

import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

/**
 * Admin-issued manual rank override applied on top of the latest computed
 * snapshot at read time. An override is keyed by (scope_type, scope_ref,
 * season, subject_type, subject_id) — one override per subject per scope.
 * When {@link com.dtached.ranking.application.service.RankingService} returns
 * rankings, overrides win over the snapshot's algorithmic rank and the list
 * is re-sorted by effective rank.
 *
 * <p>Soft-deleted rather than hard-deleted so the audit trail survives an
 * operator rolling back their own call. {@link org.hibernate.annotations.SQLRestriction}
 * filters deleted rows from default queries.
 *
 * <p>Plan F.6 — issue #767.
 */
@Entity
@Table(name = "ranking_override")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
@SQLRestriction("deleted_at IS NULL")
public class RankingOverride extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private RankingScopeType scopeType;

    @Column(name = "scope_ref", nullable = false, length = 128)
    private String scopeRef;

    @Column(name = "season")
    private Integer season;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 16)
    private RankingSubjectType subjectType;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(name = "override_rank", nullable = false)
    private Integer overrideRank;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
