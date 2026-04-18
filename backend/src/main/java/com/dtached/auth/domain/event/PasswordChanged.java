package com.dtached.auth.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted whenever a user's password is successfully changed, regardless of the
 * originating flow.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code PasswordChangedAuditListener} — in-transaction: audit row so
 *       the password change is always traceable, regardless of email delivery.</li>
 *   <li>{@code PasswordChangedEmailListener} — AFTER_COMMIT async: sends the
 *       "your password was changed" confirmation email.  Delivery failure does
 *       not roll back the password write.</li>
 * </ul>
 *
 * @param eventId    idempotency identifier
 * @param occurredAt when the password hash was written
 * @param version    schema version
 * @param userId     id of the user whose password changed
 * @param email      login email address (notification recipient)
 * @param firstName  given name (used in email greeting)
 * @param source     originating flow — see {@link PasswordChangeSource}
 */
public record PasswordChanged(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long userId,
        String email,
        String firstName,
        PasswordChangeSource source
) implements DomainEvent {

    public PasswordChanged {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(source, "source");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static PasswordChanged of(Long userId, String email, String firstName, PasswordChangeSource source) {
        return new PasswordChanged(
                UUID.randomUUID(), Instant.now(), 1,
                userId, email, firstName, source);
    }
}
