package com.dtached.uniform.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted after a {@code UniformRequest} transitions from {@code DRAFT} to
 * {@code PENDING} (coach submitted to admin for quoting).
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code UniformEmailListener} — AFTER_COMMIT async: notifies
 *       {@code info@dtachedsports.com} that a new request is awaiting quote.</li>
 * </ul>
 */
public record UniformRequestSubmitted(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long uniformRequestId,
        Long teamId,
        Long submittedByUserId
) implements DomainEvent {

    public UniformRequestSubmitted {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(uniformRequestId, "uniformRequestId");
    }

    public static UniformRequestSubmitted of(Long uniformRequestId, Long teamId, Long submittedByUserId) {
        return new UniformRequestSubmitted(
                UUID.randomUUID(), Instant.now(), 1,
                uniformRequestId, teamId, submittedByUserId);
    }
}
