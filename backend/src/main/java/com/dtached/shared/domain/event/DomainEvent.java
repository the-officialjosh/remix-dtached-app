package com.dtached.shared.domain.event;

import java.time.Instant;
import java.util.UUID;
import com.dtached.team.domain.event.CoachInvited;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.player.domain.event.PlayerCardIssued;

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
 * <p><b>Catalog.</b> The set of event types is finite and reviewed — see the
 * {@code @see} tags below. Adding a new event requires a {@code record} that
 * implements this interface and a corresponding entry in the catalog. The
 * {@code sealed} modifier was removed during the Wave 2 restructure (see
 * issue #324) because permitted subclasses now live in per-domain packages
 * (e.g. {@code com.dtached.auth.domain.event}), and the JVM's unnamed-module
 * rules disallow cross-package {@code permits} without a {@code module-info.java}.
 * A later wave may reintroduce sealing once the backend has a module descriptor.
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
public interface DomainEvent {

    /** Idempotency / correlation identifier. Immutable; generated at publish time. */
    UUID eventId();

    /** When the originating invariant was established (the write that produced the event). */
    Instant occurredAt();

    /** Schema version. Start at {@code 1}; bump on breaking field changes. */
    int version();
}
