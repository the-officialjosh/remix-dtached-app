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

    /**
     * Stored as the {@link com.dtached.event.domain.enums.GameStatus} enum
     * name (uppercase). The column type stays {@code VARCHAR} for backward
     * compatibility with existing reads, but writes must go through
     * {@link com.dtached.event.application.service.GameStatusTransitionService}
     * which only emits canonical {@code GameStatus.name()} values. A CHECK
     * constraint added in V118 enforces the enum vocabulary at the DB layer.
     */
    @Column(nullable = false)
    @Builder.Default
    private String status = "SCHEDULED";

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

    private Integer period;

    @Column(name = "clock_seconds")
    private Integer clockSeconds;

    @Column(name = "is_clock_running", nullable = false)
    @Builder.Default
    private Boolean isClockRunning = false;

    @Column(name = "clock_running_start_at")
    private LocalDateTime clockRunningStartAt;

    @Column(name = "last_scored_at")
    private LocalDateTime lastScoredAt;

    @Column(name = "last_updated_at")
    private LocalDateTime lastUpdatedAt;

    @Column(name = "round_label", length = 64)
    private String roundLabel;

    @Column(name = "game_number")
    private Integer gameNumber;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "is_forfeit", nullable = false)
    @Builder.Default
    private Boolean isForfeit = false;

    @Column(name = "forfeit_team_id")
    private Long forfeitTeamId;
}
