package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Append-only audit of game status transitions. Written by the live-scoring
 * portal on every state change (SCHEDULED → LIVE → HALFTIME → FINAL etc.) so
 * standings and brackets can correctly attribute who moved a game between
 * statuses. See {@code V82__game_status_columns.sql}.
 */
@Entity
@Table(name = "game_status_history")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class GameStatusHistory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @Column(name = "from_status", length = 32)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, length = 32)
    private String toStatus;

    @Column(name = "changed_by_user_id")
    private Long changedByUserId;

    @Column(length = 255)
    private String reason;
}
