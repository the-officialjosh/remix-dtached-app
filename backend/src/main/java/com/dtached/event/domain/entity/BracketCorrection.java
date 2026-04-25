package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Durable audit record for admin bracket-node winner corrections.
 *
 * <p>Written by {@code AdminBracketCorrectionService.correctWinner}. Each row
 * captures the before/after winner team ids, the admin user id, and an optional
 * free-text reason. Soft-delete semantics are inherited from
 * {@link SoftDeletableEntity}.
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
@Entity
@Table(name = "bracket_correction")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class BracketCorrection extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bracket_node_id", nullable = false)
    private BracketNode bracketNode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "old_winner_team_id")
    private Team oldWinnerTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "new_winner_team_id", nullable = false)
    private Team newWinnerTeam;

    @Column(name = "admin_user_id")
    private Long adminUserId;

    @Column(length = 500)
    private String reason;
}
