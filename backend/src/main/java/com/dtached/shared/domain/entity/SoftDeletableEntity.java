package com.dtached.shared.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * Shared base for entities with soft-delete semantics.
 *
 * <p>Extends {@link BaseEntity} to inherit the synthetic id (and the id-based
 * {@code equals}/{@code hashCode}), and contributes a nullable
 * {@code deleted_at} column plus the class-level {@link SQLRestriction} that
 * filters tombstoned rows out of all reads via Hibernate (queries,
 * associations, and @OneToMany fetches alike).
 *
 * <p>Replaces the per-entity {@code @SQLRestriction("deleted_at IS NULL")}
 * annotation that used to appear on User, TournamentEvent, Team, Player,
 * Payment, Notification, and Game.
 *
 * <p>No {@code @EqualsAndHashCode} here — subclasses inherit the id-based
 * equality generated on {@link BaseEntity}. Declaring
 * {@code @EqualsAndHashCode(of = "id")} on a subclass of a MappedSuperclass
 * silently no-ops because Lombok cannot resolve the inherited field, producing
 * a broken equals that returns {@code true} for any two instances of the same
 * type.
 */
@MappedSuperclass
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public abstract class SoftDeletableEntity extends BaseEntity {

    @Column(name = "deleted_at")
    protected LocalDateTime deletedAt;
}
