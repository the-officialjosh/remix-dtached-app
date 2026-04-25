package com.dtached.event.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;
import com.dtached.shared.domain.entity.SoftDeletableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * A single recorded player stat event attached to a game. References a
 * {@link StatDefinition} for the stat type's metadata (sport format, side,
 * aggregate strategy).
 *
 * <p>Soft-deletable so a mis-recorded play can be reverted without losing
 * audit trail; the {@code @SQLRestriction} on {@link SoftDeletableEntity}
 * filters deleted rows out of all reads transparently.
 *
 * <p>References issue #746 — Tournament v2 E.2.
 */
@Entity
@Table(name = "player_game_stat")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PlayerGameStat extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stat_definition_id", nullable = false)
    private StatDefinition statDefinition;

    @Column(name = "stat_value", nullable = false)
    @Builder.Default
    private Integer value = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_user_id")
    private User recordedBy;

    @Column(name = "occurred_at")
    private LocalDateTime occurredAt;

    @Column(length = 512)
    private String notes;
}
