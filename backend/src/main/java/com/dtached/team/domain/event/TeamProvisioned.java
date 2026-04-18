package com.dtached.team.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.event.DomainEvent;

/**
 * Emitted when a new {@code Team} row has been persisted together with its
 * head-coach {@code TeamStaff} link and default division. The database invariant
 * is already established when this event fires.
 *
 * <p><b>Known listeners</b> (keep this list current — it is the entry point for
 * anyone reading {@code TeamOnboardingService}):
 * <ul>
 *   <li>{@code TeamAuditListener} — in-transaction: writes an audit log row.</li>
 *   <li>{@code TeamEmailListener} — AFTER_COMMIT async: sends the coach welcome email.</li>
 *   <li>{@code TeamNotificationListener} — AFTER_COMMIT async: creates an in-app notification.</li>
 * </ul>
 *
 * @param eventId          unique idempotency identifier (UUID)
 * @param occurredAt       when the team was provisioned
 * @param version          schema version (start at 1)
 * @param teamId           database id of the newly-provisioned team
 * @param teamName         display name of the team
 * @param teamTag          generated short tag, e.g. {@code DTX-ABCDEF}
 * @param city             city where the team is based (nullable)
 * @param coachUserId      database id of the head-coach user
 * @param coachEmail       login email of the head coach (lowercased, trimmed)
 * @param coachTempPassword plaintext temporary password for newly-created coaches, or
 *                         {@code null} when an existing user account was linked
 * @param divisionInviteCode player invite code for the default division
 */
public record TeamProvisioned(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long teamId,
        String teamName,
        String teamTag,
        String city,
        Long coachUserId,
        String coachEmail,
        String coachTempPassword,
        String divisionInviteCode
) implements DomainEvent {

    public TeamProvisioned {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(teamId, "teamId");
        Objects.requireNonNull(teamName, "teamName");
        Objects.requireNonNull(teamTag, "teamTag");
        Objects.requireNonNull(coachUserId, "coachUserId");
        Objects.requireNonNull(coachEmail, "coachEmail");
        Objects.requireNonNull(divisionInviteCode, "divisionInviteCode");
    }

    /** Convenience factory that stamps {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static TeamProvisioned of(Long teamId,
                                     String teamName,
                                     String teamTag,
                                     String city,
                                     Long coachUserId,
                                     String coachEmail,
                                     String coachTempPassword,
                                     String divisionInviteCode) {
        return new TeamProvisioned(
                UUID.randomUUID(), Instant.now(), 1,
                teamId, teamName, teamTag, city,
                coachUserId, coachEmail, coachTempPassword, divisionInviteCode);
    }

    /** True when the coach user account was newly created by this provisioning. */
    public boolean isNewCoachUser() {
        return coachTempPassword != null;
    }
}
