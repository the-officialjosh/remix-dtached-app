package com.dtached.checkin.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

/**
 * On-site check-in row for a (player, event) pair (issue #855 H.7).
 *
 * <p>Foreign keys are stored as plain {@code Long} columns — the checkin module
 * deliberately does not import {@code Player}, {@code Team}, {@code TournamentEvent},
 * or {@code EventDivision} entities (same precedent as {@link PlayerEventQr} and
 * {@code Payment.eventRegistrationId}). The DB still enforces integrity via
 * {@code REFERENCES} in {@code V101__event_check_in.sql}.
 *
 * <p>Soft-deleted rows are filtered out globally via {@link SQLRestriction} — the
 * admin dashboard never sees deleted rows without explicitly bypassing the
 * filter. The {@code resolved_*} columns back H.8 flag-state workflows.
 */
@Entity
@Table(
        name = "event_check_in",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_event_check_in_event_player",
                columnNames = {"event_id", "player_id"}
        )
)
@SQLRestriction("deleted_at IS NULL")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class EventCheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "player_id", nullable = false)
    private Long playerId;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "division_id", nullable = false)
    private Long divisionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private CheckInStatus status = CheckInStatus.PENDING;

    @Column(name = "checked_in_by")
    private Long checkedInByUserId;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolved_reason")
    private CheckInResolveReason resolvedReason;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by")
    private Long resolvedByUserId;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false)
    private LocalDateTime updatedAt;
}
