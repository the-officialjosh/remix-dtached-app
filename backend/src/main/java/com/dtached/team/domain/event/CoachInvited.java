package com.dtached.team.domain.event;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.event.DomainEvent;

/**
 * Emitted when a coach joins a team (either by redeeming a division invite code
 * or via direct head-coach invitation). The {@code TeamStaff} row is already
 * persisted, typically with status {@code PENDING_APPROVAL}.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code MembershipAuditListener} — in-transaction: audit row.</li>
 *   <li>{@code MembershipNotificationListener} — AFTER_COMMIT async: notify the
 *       head coach that a new coach has requested to join.</li>
 * </ul>
 *
 * @param eventId       idempotency identifier
 * @param occurredAt    when the staff row was created
 * @param version       schema version
 * @param teamStaffId   id of the new TeamStaff row
 * @param userId        id of the invited user
 * @param userEmail     login email of that user
 * @param teamId        team the coach joined
 * @param teamName      display name of the team
 * @param role          e.g. {@code HEAD_COACH}, {@code ASSISTANT_COACH},
 *                      {@code TEAM_MANAGER}
 * @param divisionIds   divisions the coach is scoped to (may be empty)
 * @param invitedByUserId user that invited this coach (nullable for invite-code flow)
 */
public record CoachInvited(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long teamStaffId,
        Long userId,
        String userEmail,
        Long teamId,
        String teamName,
        String role,
        List<Long> divisionIds,
        Long invitedByUserId
) implements DomainEvent {

    public CoachInvited {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(teamStaffId, "teamStaffId");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(teamId, "teamId");
        Objects.requireNonNull(role, "role");
        divisionIds = divisionIds == null ? List.of() : List.copyOf(divisionIds);
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static CoachInvited of(Long teamStaffId,
                                  Long userId,
                                  String userEmail,
                                  Long teamId,
                                  String teamName,
                                  String role,
                                  List<Long> divisionIds,
                                  Long invitedByUserId) {
        return new CoachInvited(
                UUID.randomUUID(), Instant.now(), 1,
                teamStaffId, userId, userEmail,
                teamId, teamName, role, divisionIds, invitedByUserId);
    }
}
