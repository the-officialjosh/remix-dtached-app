package com.dtached.event.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Immutable record of a staff score correction (plan C.11 / #805). A row
 * captures the before/after snapshot, the reason, and the user who made
 * the call. Corrections never mutate prior {@link GamePlay} rows — they
 * append a reversal row instead — so this table + game_play together
 * form the full audit trail.
 */
@Entity
@Table(name = "game_score_correction")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class GameScoreCorrection extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    /** Optional — a correction may adjust the running total without
     *  pinning to a single prior play. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "play_id")
    private GamePlay play;

    @Column(name = "previous_home_score", nullable = false)
    private Integer previousHomeScore;

    @Column(name = "previous_away_score", nullable = false)
    private Integer previousAwayScore;

    @Column(name = "new_home_score", nullable = false)
    private Integer newHomeScore;

    @Column(name = "new_away_score", nullable = false)
    private Integer newAwayScore;

    @Column(nullable = false, length = 500)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "corrected_by_user_id", nullable = false)
    private User correctedBy;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;
}
