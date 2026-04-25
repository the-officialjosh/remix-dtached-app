package com.dtached.auth.domain.entity;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.shared.domain.enums.UserEventScopeType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Per-event, per-user capability grant. One row per (user, event, scope). See
 * {@link UserEventScopeType} for the scope semantics and the Wave-1 migration
 * {@code V84__user_event_scope.sql} for the DB layout.
 *
 * <p>Revocation is soft: {@code revokedAt} is set rather than deleting the row,
 * so audit trails remain intact. The partial unique index in V84 only covers
 * active (revoked_at IS NULL) rows, so the same grant can be reissued later.
 */
@Entity
@Table(name = "user_event_scopes")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class UserEventScope extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private UserEventScopeType scope;

    @Column(name = "granted_by_user_id")
    private Long grantedByUserId;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;
}
