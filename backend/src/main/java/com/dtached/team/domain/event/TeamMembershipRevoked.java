package com.dtached.team.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.event.DomainEvent;
import com.dtached.player.domain.entity.Player;

/**
 * Emitted when a player's or staff member's team membership is revoked —
 * whether by rejection of a join request, removal from staff, or a voluntary
 * departure. The underlying row has already been updated to a non-active
 * status when this event fires.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code MembershipAuditListener} — in-transaction: audit row.</li>
 *   <li>{@code MembershipNotificationListener} — AFTER_COMMIT async: notify the
 *       affected user and the team head coach.</li>
 * </ul>
 *
 * @param eventId     idempotency identifier
 * @param occurredAt  when the membership was revoked
 * @param version     schema version
 * @param memberType  {@code PLAYER} or {@code STAFF}
 * @param memberId    id of the Player row (for PLAYER) or TeamStaff row (for STAFF)
 * @param userId      underlying user id
 * @param userEmail   login email of that user
 * @param teamId      id of the team the member was removed from
 * @param teamName    display name of the team
 * @param reason      short machine-readable reason
 *                    ({@code REJECTED}, {@code REMOVED}, {@code LEFT}, etc.)
 * @param performedByUserId user that performed the revocation (nullable if
 *                    voluntary / system-triggered)
 */
public record TeamMembershipRevoked(
        UUID eventId,
        Instant occurredAt,
        int version,
        String memberType,
        Long memberId,
        Long userId,
        String userEmail,
        Long teamId,
        String teamName,
        String reason,
        Long performedByUserId
) implements DomainEvent {

    public TeamMembershipRevoked {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(memberType, "memberType");
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(teamId, "teamId");
        Objects.requireNonNull(reason, "reason");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static TeamMembershipRevoked of(String memberType,
                                           Long memberId,
                                           Long userId,
                                           String userEmail,
                                           Long teamId,
                                           String teamName,
                                           String reason,
                                           Long performedByUserId) {
        return new TeamMembershipRevoked(
                UUID.randomUUID(), Instant.now(), 1,
                memberType, memberId, userId, userEmail,
                teamId, teamName, reason, performedByUserId);
    }
}
