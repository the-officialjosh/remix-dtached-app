package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@Entity
@Table(name = "team_requests")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class TeamRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    @JsonIgnoreProperties("players")
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    @JsonIgnoreProperties("team")
    private Player player;

    @Column(nullable = false)
    private String direction;

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

    /** JOIN or TRANSFER */
    @Column(name = "request_type", nullable = false)
    @Builder.Default
    private String requestType = "JOIN";

    /** The team the player is leaving (only for TRANSFER) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "from_team_id")
    @JsonIgnoreProperties("players")
    private Team fromTeam;

}
