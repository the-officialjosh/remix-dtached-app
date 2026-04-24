package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * A single matchup slot within a {@link Bracket}.
 *
 * <p>Nodes form a directed graph via {@link #winnerAdvancesToNode} and
 * {@link #loserAdvancesToNode} self-references, enabling DOUBLE_ELIM routing
 * without extra tables.  The partial unique index
 * {@code idx_bracket_node_uniq(bracket_id, node_number) WHERE deleted_at IS NULL}
 * enforces no duplicate active node numbers per bracket.
 *
 * <p>Soft-delete semantics are inherited from {@link SoftDeletableEntity}.
 *
 * <p>Issue #756 — Tournament v2 B.7.
 */
@Entity
@Table(name = "bracket_node")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class BracketNode extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bracket_id", nullable = false)
    private Bracket bracket;

    @Column(name = "node_number", nullable = false)
    private Integer nodeNumber;

    @Column(nullable = false)
    private Integer round;

    @Column(name = "position_in_round", nullable = false)
    private Integer positionInRound;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "home_team_id")
    private Team homeTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "away_team_id")
    private Team awayTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_team_id")
    private Team winnerTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id")
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_advances_to_node_id")
    private BracketNode winnerAdvancesToNode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loser_advances_to_node_id")
    private BracketNode loserAdvancesToNode;

    @Column(name = "seed_home")
    private Integer seedHome;

    @Column(name = "seed_away")
    private Integer seedAway;
}
