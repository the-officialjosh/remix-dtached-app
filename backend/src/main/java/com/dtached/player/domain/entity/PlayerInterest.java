package com.dtached.player.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "player_interests",
       uniqueConstraints = @UniqueConstraint(columnNames = {"team_id", "player_id", "direction"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class PlayerInterest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    /** TEAM_TO_PLAYER or PLAYER_TO_TEAM */
    @Column(nullable = false)
    private String direction;

    /** PENDING, MATCHED, APPROVED, REJECTED */
    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

}
