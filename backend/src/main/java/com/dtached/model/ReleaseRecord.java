package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Immutable audit record of a player being released from a team.
 *
 * <p><b>Intentional denormalization:</b> {@code playerName}, {@code teamName},
 * and {@code releasedByName} are snapshot values captured at release time.
 * They must NOT be replaced with entity references — the audit trail preserves
 * the names as they were when the release occurred.</p>
 */
@Entity
@Table(name = "release_records")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@EqualsAndHashCode(of = "id")
public class ReleaseRecord {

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

    @Column(name = "released_by_user_id", nullable = false)
    private Long releasedByUserId;

    @Column(name = "released_by_name")
    private String releasedByName;

    @Column(length = 50)
    private String reason;

    @Column(name = "released_at", nullable = false)
    @Builder.Default
    private LocalDateTime releasedAt = LocalDateTime.now();
}
