package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.TeamInvite;

@Entity
@Table(name = "invite_redemptions")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class InviteRedemption extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invite_code_id", nullable = false)
    private TeamInvite invite;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "redeemed_by_user_id", nullable = false)
    private User redeemedBy;

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedBy;

    /**
     * Domain-event timestamp: the instant the invite code was redeemed (distinct from
     * {@link com.dtached.shared.domain.entity.BaseEntity#createdAt}).
     *
     * <p>A redemption row may be created (with {@code createdAt} set by
     * {@link org.hibernate.annotations.CreationTimestamp}) in a {@code PENDING} state before
     * the coach reviews and approves it.  {@code redeemedAt} therefore records the moment
     * of the redemption action itself, not merely when the database row was written.
     */
    @Column(name = "redeemed_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime redeemedAt = LocalDateTime.now();

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;
}
