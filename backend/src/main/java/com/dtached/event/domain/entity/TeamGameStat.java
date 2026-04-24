package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Persisted team-level aggregate of {@link PlayerGameStat} rows for a single
 * game, keyed by (game, team, statDefinition). One row per stat definition
 * per team per game, holding the value reduced by
 * {@link StatDefinition#getAggregateType()} (SUM / MAX / COUNT).
 *
 * <p>Recomputed wholesale (delete-and-insert) by
 * {@link com.dtached.event.application.service.TeamStatAggregationService#recalculate(Long)}
 * inside the same transaction as every PlayerStatService mutation, so reads
 * are always consistent with the live player_game_stat data.
 *
 * <p>References issue #752 — Tournament v2 E.3.
 */
@Entity
@Table(
        name = "team_game_stat",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_team_game_stat_game_team_def",
                columnNames = {"game_id", "team_id", "stat_definition_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class TeamGameStat extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stat_definition_id", nullable = false)
    private StatDefinition statDefinition;

    @Column(name = "stat_value", nullable = false)
    @Builder.Default
    private Long value = 0L;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
