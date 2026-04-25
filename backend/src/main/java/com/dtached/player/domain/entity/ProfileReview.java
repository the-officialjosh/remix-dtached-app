package com.dtached.player.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.enums.ProfileReviewStatus;
import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Admin moderation row for a {@link Player} scouting profile (issue #790).
 *
 * <p>Lifecycle: PENDING → APPROVED | REJECTED | CHANGES_REQUESTED. Each
 * resubmission inserts a new row instead of mutating an existing one — the
 * full review history is preserved for auditability.
 *
 * <p>Plain {@link BaseEntity} (not soft-delete) — review rows are append-only
 * audit records.
 */
@Entity
@Table(name = "profile_review")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = false, of = "id")
public class ProfileReview extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private ProfileReviewStatus status = ProfileReviewStatus.PENDING;

    @Column(name = "submitted_at", nullable = false)
    @Builder.Default
    private LocalDateTime submittedAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(length = 500)
    private String reason;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
