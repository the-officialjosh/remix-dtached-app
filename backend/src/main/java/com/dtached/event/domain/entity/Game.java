package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "games")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Game extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "home_team_id", nullable = false)
    private Team homeTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "away_team_id", nullable = false)
    private Team awayTeam;

    private String field;

    @Column(nullable = false)
    @Builder.Default
    private String type = "7v7";

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(nullable = false)
    @Builder.Default
    private String status = "scheduled";

    @Column(name = "home_score", nullable = false) @Builder.Default private Integer homeScore = 0;
    @Column(name = "away_score", nullable = false) @Builder.Default private Integer awayScore = 0;

    @Column(name = "possession_team_id")
    private Long possessionTeamId;

    @Column(name = "current_down")
    private Integer currentDown;

    private String distance;

    @Column(name = "yard_line")
    private String yardLine;

    @Column(name = "stream_url")
    private String streamUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private TournamentEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id")
    private EventDivision division;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "field_id")
    private Field fieldEntity;

    private String round;
}
