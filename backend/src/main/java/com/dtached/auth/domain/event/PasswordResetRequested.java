package com.dtached.auth.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.dtached.auth.application.service.AuthService;

/**
 * Emitted from {@code AuthService.requestPasswordReset()} when a password-reset
 * token has been persisted for a real account.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code PasswordResetEmailListener} — AFTER_COMMIT async: sends the
 *       reset-link email.  Email delivery failure does not roll back the token write.</li>
 * </ul>
 *
 * @param eventId     idempotency identifier
 * @param occurredAt  when the reset token was persisted
 * @param version     schema version
 * @param userId      id of the user requesting the reset
 * @param email       login email address (reset link recipient)
 * @param firstName   given name (used in email greeting; may be null)
 * @param resetToken  the raw reset token (sent in email; not logged)
 */
public record PasswordResetRequested(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long userId,
        String email,
        String firstName,
        String resetToken
) implements DomainEvent {

    public PasswordResetRequested {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(resetToken, "resetToken");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static PasswordResetRequested of(Long userId, String email, String firstName,
                                             String resetToken) {
        return new PasswordResetRequested(
                UUID.randomUUID(), Instant.now(), 1,
                userId, email, firstName, resetToken);
    }
}
