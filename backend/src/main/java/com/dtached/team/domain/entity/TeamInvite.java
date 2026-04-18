package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "team_invites")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class TeamInvite extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(name = "invite_code", nullable = false, unique = true)
    private String inviteCode;

    private String email;

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "target_account_type")
    private String targetAccountType;

    @Column(name = "target_role")
    private String targetRole;

    @Column(name = "allowed_division_ids")
    private String allowedDivisionIds;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    @Column(name = "max_uses")
    @Builder.Default
    private Integer maxUses = 1;

    @Column(name = "use_count", nullable = false)
    @Builder.Default
    private Integer useCount = 0;

    /**
     * Revoke this invite, preventing any future redemption.
     *
     * <p>Flips {@code status} to {@code REVOKED}. Centralizing the transition here
     * ensures all revocation paths (coach revoke via
     * {@link com.dtached.team.application.service.DirectInviteService#revokeInvite} and the
     * expiry check in {@link com.dtached.team.application.service.InviteService#validateTeamInvite})
     * apply a consistent guard instead of raw setter calls that could silently
     * overwrite a terminal state like {@code EXHAUSTED} or {@code ACCEPTED}.
     *
     * @throws IllegalStateException if the invite is already in a terminal status
     *                               ({@code REVOKED}, {@code ACCEPTED},
     *                               {@code DECLINED}, or {@code EXHAUSTED}) —
     *                               revoking a terminal invite is a no-op that
     *                               likely indicates a logic error in the caller
     */
    public void revoke() {
        if ("REVOKED".equals(this.status)
                || "ACCEPTED".equals(this.status)
                || "DECLINED".equals(this.status)
                || "EXHAUSTED".equals(this.status)) {
            throw new IllegalStateException(
                    "Cannot revoke invite with status " + this.status);
        }
        this.status = "REVOKED";
    }
}
