package com.dtached.events;

import java.time.Instant;
import java.util.UUID;

/**
 * Root marker for all in-process domain events published via Spring's
 * {@link org.springframework.context.ApplicationEventPublisher}.
 *
 * <p>Every event carries three cross-cutting fields:
 * <ul>
 *   <li>{@link #eventId()} — unique identifier used for idempotency (log correlation
 *       or downstream outbox deduplication).</li>
 *   <li>{@link #occurredAt()} — monotonic-enough ordering hint for diagnostics.</li>
 *   <li>{@link #version()} — schema version. Bump when a breaking field change
 *       lands so listeners can safely dispatch on the version they understand.</li>
 * </ul>
 *
 * <p>The type is <b>sealed</b>: the event catalog is finite and reviewed. To add
 * a new event, amend the {@code permits} clause and add a {@code record} under
 * {@code com.dtached.events}. This keeps the catalog visible and forces a
 * deliberate decision rather than silent drift.
 *
 * <p><b>Scope:</b> in-process only. Cross-service / webhook delivery (Stripe,
 * DocuSign) must go through a durable outbox + polling worker — not this pattern.
 *
 * @see TeamProvisioned
 * @see CheckoutCompleted
 * @see PlayerJoinedTeam
 * @see PaymentFulfilled
 * @see EventRegistered
 * @see TeamMembershipRevoked
 * @see CoachInvited
 * @see PlayerCardIssued
 * @see PasswordResetRequested
 * @see PasswordChanged
 * @see EmailVerified
 */
public sealed interface DomainEvent
        permits TeamProvisioned,
                CheckoutCompleted,
                PlayerJoinedTeam,
                PaymentFulfilled,
                EventRegistered,
                TeamMembershipRevoked,
                CoachInvited,
                PlayerCardIssued,
                PasswordResetRequested,
                PasswordChanged,
                EmailVerified {

    /** Idempotency / correlation identifier. Immutable; generated at publish time. */
    UUID eventId();

    /** When the originating invariant was established (the write that produced the event). */
    Instant occurredAt();

    /** Schema version. Start at {@code 1}; bump on breaking field changes. */
    int version();
}
