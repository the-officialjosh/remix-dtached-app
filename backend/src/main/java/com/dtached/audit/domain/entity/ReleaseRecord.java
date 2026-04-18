package com.dtached.audit.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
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
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class ReleaseRecord extends BaseEntity {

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

    /**
     * Domain-event timestamp: the instant the player was released from the team (distinct from
     * {@link com.dtached.shared.domain.entity.BaseEntity#createdAt}).
     *
     * <p>{@code releasedAt} records when the business event occurred — a coach or admin
     * triggered the release action — and is the authoritative timestamp shown in the audit
     * trail.  {@code createdAt} (inherited from {@link BaseEntity}) records when this audit
     * row was written to the database; in practice they coincide, but they must remain
     * separate so future asynchronous or batch audit-write paths do not silently mislead
     * reviewers about when a player left a team.
     */
    @Column(name = "released_at", nullable = false)
    @Builder.Default
    private LocalDateTime releasedAt = LocalDateTime.now();
}
