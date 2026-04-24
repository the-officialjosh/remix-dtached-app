package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Per-event configuration for forfeit scoring.
 *
 * <p>When a game is marked as {@code is_forfeit = true}, {@code StandingsService}
 * applies {@link #forfeitWinnerScore} points-for to the non-forfeiting team and
 * {@link #forfeitLoserScore} to the forfeiting team. Events without a row fall
 * back to 20-0 at the application layer.
 *
 * <p>Issue #744 — Tournament v2 B.4.
 */
@Entity
@Table(name = "event_forfeit_defaults")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class EventForfeitDefaults extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Column(name = "forfeit_winner_score", nullable = false)
    @Builder.Default
    private Integer forfeitWinnerScore = 20;

    @Column(name = "forfeit_loser_score", nullable = false)
    @Builder.Default
    private Integer forfeitLoserScore = 0;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
