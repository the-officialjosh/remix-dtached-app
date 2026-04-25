package com.dtached.event.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.enums.PlayType;
import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.team.domain.entity.Team;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Append-only play-by-play entry (plan C.9 / #777). Created atomically
 * with score writes; correction flow (C.11) writes reversal rows rather
 * than mutating history. Score snapshot is captured per-row so the
 * timeline can be reconstructed without replaying every previous play.
 */
@Entity
@Table(name = "game_play")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class GamePlay extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @Column(nullable = false)
    private Integer period;

    @Column(name = "clock_seconds", nullable = false)
    private Integer clockSeconds;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Enumerated(EnumType.STRING)
    @Column(name = "play_type", nullable = false, length = 40)
    private PlayType playType;

    @Column(length = 255)
    private String description;

    @Column(name = "home_score_after", nullable = false)
    private Integer homeScoreAfter;

    @Column(name = "away_score_after", nullable = false)
    private Integer awayScoreAfter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdByUser;
}
