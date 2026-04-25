package com.dtached.event.domain.entity;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.enums.AwardType;
import com.dtached.player.domain.entity.Player;
import com.dtached.shared.domain.entity.SoftDeletableEntity;
import com.dtached.team.domain.entity.Team;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Manual, non-statistical recognition (GAME_MVP, EVENT_MVP, OFFENSIVE_MVP,
 * etc.) assigned to a player by tournament staff. Soft-deletable so reassigning
 * an award doesn't lose history.
 *
 * <p>Uniqueness is enforced at the DB level by a partial unique index on
 * {@code (event_id, award_type, player_id) WHERE deleted_at IS NULL} (V117).
 *
 * <p>References issues #835 (E.10), #851 (E.11), #862 (E.12).
 */
@Entity
@Table(name = "award")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class Award extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id")
    private EventDivision division;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id")
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @Enumerated(EnumType.STRING)
    @Column(name = "award_type", nullable = false, length = 64)
    private AwardType awardType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "awarded_by")
    private User awardedBy;

    @Column(name = "awarded_at", nullable = false)
    @Builder.Default
    private LocalDateTime awardedAt = LocalDateTime.now();

    @Column(length = 512)
    private String notes;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
