/**
 * Domain events catalog. Each event is a {@code record} implementing the sealed
 * {@link com.dtached.shared.domain.event.DomainEvent} interface and is published via
 * Spring's {@link org.springframework.context.ApplicationEventPublisher}.
 *
 * <h2>Catalog</h2>
 * <ul>
 *   <li>{@link com.dtached.team.domain.event.TeamProvisioned} — team + head coach created</li>
 *   <li>{@link com.dtached.payment.domain.event.CheckoutCompleted} — Stripe session verified, Payment flipped</li>
 *   <li>{@link com.dtached.payment.domain.event.PaymentFulfilled} — downstream side effect of a payment persisted</li>
 *   <li>{@link com.dtached.team.domain.event.PlayerJoinedTeam} — player requested to join a team</li>
 *   <li>{@link com.dtached.registration.domain.event.EventRegistered} — tournament registration created</li>
 *   <li>{@link com.dtached.team.domain.event.TeamMembershipRevoked} — player / staff removed or rejected</li>
 *   <li>{@link com.dtached.team.domain.event.CoachInvited} — coach joined a team as staff</li>
 *   <li>{@link com.dtached.player.domain.event.PlayerCardIssued} — PlayerCard created or activated</li>
 *   <li>{@link com.dtached.auth.domain.event.PasswordResetRequested} — password-reset token issued</li>
 *   <li>{@link com.dtached.auth.domain.event.PasswordChanged} — password successfully changed</li>
 *   <li>{@link com.dtached.auth.domain.event.EmailVerified} — user email confirmed via token</li>
 * </ul>
 *
 * <h2>Phase rule (invariants vs side effects)</h2>
 * <p>Listeners are split by transactional phase:
 * <ul>
 *   <li><b>In-transaction</b> — {@code @EventListener}. Used for <i>invariants</i>:
 *       audit rows, counters. If these fail, the whole transaction rolls back —
 *       that is exactly the desired behaviour because the event should never
 *       exist without its audit trail.</li>
 *   <li><b>AFTER_COMMIT async</b> —
 *       {@code @TransactionalEventListener(phase = AFTER_COMMIT)} +
 *       {@code @Async("notificationExecutor")}.
 *       Used for <i>external side effects</i>: email, push, webhooks. A failure
 *       in these must <b>not</b> roll back the business write; the listener
 *       catches and logs the exception itself and may retry via Resilience4j
 *       or a durable outbox.</li>
 * </ul>
 *
 * <p>Listener naming follows {@code {Aggregate}{Subsystem}Listener}, e.g.
 * {@code TeamAuditListener}, {@code TeamEmailListener},
 * {@code MembershipNotificationListener}.
 *
 * <h2>Scope</h2>
 * <p><b>In-process only.</b> Cross-service / webhook delivery (Stripe,
 * DocuSign) needs a durable outbox + polling worker — not this pattern.
 */
package com.dtached.shared.domain.event;
