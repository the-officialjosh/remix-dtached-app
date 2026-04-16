package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Immutable audit record of a player joining, leaving, or transferring between teams.
 *
 * <p><b>Intentional denormalization:</b> {@code playerName}, {@code teamName},
 * {@code performedByName}, and {@code previousTeamName} are stored as snapshot
 * values captured at movement time. They are NOT entity references because the
 * audit trail must preserve the name the player/team had at that moment — a
 * later name change must not rewrite history. Stale names are a feature, not
 * a bug.</p>
 */
@Entity
@Table(name = "roster_movements")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@EqualsAndHashCode(of = "id")
public class RosterMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "player_id", nullable = false)
    private Long playerId;

    @Column(name = "player_name")
    private String playerName;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "team_name")
    private String teamName;

    /** JOIN, RELEASE, TRANSFER_IN, TRANSFER_OUT */
    @Column(name = "movement_type", nullable = false, length = 50)
    private String movementType;

    /** INVITE_CODE, COACH_REQUEST, PLAYER_REQUEST, MATCH_APPROVAL, ADMIN_OVERRIDE, COACH_RELEASE */
    @Column(length = 50)
    private String source;

    @Column(name = "performed_by_user_id")
    private Long performedByUserId;

    @Column(name = "performed_by_name")
    private String performedByName;

    @Column(name = "previous_team_id")
    private Long previousTeamId;

    @Column(name = "previous_team_name")
    private String previousTeamName;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
