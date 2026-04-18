package com.dtached.registration.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted when a team or individual registers for a tournament event — the
 * registration row is already persisted with status {@code PENDING_PAYMENT} or
 * {@code ACTIVE}.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li><i>Planned (RFC B2):</i> {@code RegistrationAuditListener} — in-transaction: audit row.</li>
 *   <li><i>Planned (RFC B2):</i> {@code RegistrationEmailListener} — AFTER_COMMIT async: confirmation email.</li>
 * </ul>
 * <p>The record is in the catalogue now (sealed type forces consideration);
 * orchestrator publishing + listeners land with RFC B2.
 *
 * @param eventId         idempotency identifier
 * @param occurredAt      when the registration row was created
 * @param version         schema version
 * @param registrationId  database id of the registration row
 * @param tournamentId    id of the tournament / event the registration belongs to
 * @param teamId          team id if this is a team registration, else {@code null}
 * @param userId          user that triggered the registration
 * @param userEmail       login email of that user
 * @param registrationType {@code TEAM} or {@code INDIVIDUAL}
 * @param status          registration status at creation time
 *                        (e.g. {@code PENDING_PAYMENT}, {@code ACTIVE})
 */
public record EventRegistered(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long registrationId,
        Long tournamentId,
        Long teamId,
        Long userId,
        String userEmail,
        String registrationType,
        String status
) implements DomainEvent {

    public EventRegistered {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(registrationId, "registrationId");
        Objects.requireNonNull(tournamentId, "tournamentId");
        Objects.requireNonNull(registrationType, "registrationType");
        Objects.requireNonNull(status, "status");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static EventRegistered of(Long registrationId,
                                     Long tournamentId,
                                     Long teamId,
                                     Long userId,
                                     String userEmail,
                                     String registrationType,
                                     String status) {
        return new EventRegistered(
                UUID.randomUUID(), Instant.now(), 1,
                registrationId, tournamentId, teamId, userId, userEmail,
                registrationType, status);
    }
}
