package com.dtached.auth.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import com.dtached.auth.application.service.AuthService;

/**
 * Emitted from {@code AuthService.confirmEmail()} after the confirmation token
 * is validated and the user's email is marked as verified.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code EmailVerifiedListener} — AFTER_COMMIT async: sends the welcome
 *       email.  Delivery failure does not roll back the email-verified write.</li>
 * </ul>
 *
 * @param eventId    idempotency identifier
 * @param occurredAt when the email was confirmed
 * @param version    schema version
 * @param userId     id of the user who confirmed their email
 * @param email      the confirmed email address
 * @param firstName  given name (used in welcome email greeting)
 */
public record EmailVerified(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long userId,
        String email,
        String firstName
) implements DomainEvent {

    public EmailVerified {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(email, "email");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static EmailVerified of(Long userId, String email, String firstName) {
        return new EmailVerified(
                UUID.randomUUID(), Instant.now(), 1,
                userId, email, firstName);
    }
}
