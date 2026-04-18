package com.dtached.payment.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted when a Stripe {@code checkout.session.completed} webhook has been
 * verified and the primary {@code Payment} row(s) have been flipped to
 * {@code COMPLETED}. Downstream registration / player-card side effects are
 * signalled by the narrower {@link PaymentFulfilled} event.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code PaymentAuditListener} — in-transaction: writes a webhook-received audit row.</li>
 *   <li>{@code PaymentEmailListener} — AFTER_COMMIT async: sends a receipt email.</li>
 * </ul>
 *
 * @param eventId          idempotency identifier
 * @param occurredAt       when the session was marked complete
 * @param version          schema version
 * @param paymentId        primary Payment row id (first in a bulk session)
 * @param userId           user that initiated checkout
 * @param stripeSessionId  Stripe checkout session id
 * @param amount           primary-row amount in major units (e.g. CAD dollars).
 *                         <b>Does not sum bulk sessions</b> — use
 *                         {@link #totalAmountCents} for receipts / notifications
 *                         that need the full session total.
 * @param totalAmountCents summed amount across every settled Payment row in
 *                         this checkout session, in minor units (cents).
 *                         Drives the receipt email and in-app notification so
 *                         bulk checkouts (e.g. 3 team entries at $30 each)
 *                         render {@code $90.00} instead of the first line's
 *                         {@code $30.00}. See issue #350.
 * @param currency         ISO-4217 currency code, e.g. {@code CAD}
 * @param purpose          what the payment was for
 *                         (e.g. {@code PLAYER_CARD_SELF}, {@code PLAYER_CARD_BY_COACH},
 *                         {@code TEAM_ENTRY}, {@code PLAYER_EVENT_ENTRY}, {@code PACKAGE_UPGRADE})
 * @param targetId         downstream target id — player, registration, etc (nullable)
 */
public record CheckoutCompleted(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long paymentId,
        Long userId,
        String stripeSessionId,
        BigDecimal amount,
        Integer totalAmountCents,
        String currency,
        String purpose,
        Long targetId
) implements DomainEvent {

    public CheckoutCompleted {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(stripeSessionId, "stripeSessionId");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(totalAmountCents, "totalAmountCents");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(purpose, "purpose");
    }

    /**
     * Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}.
     *
     * <p>Full factory — callers pass an explicit {@code totalAmountCents} so
     * bulk sessions aggregate correctly. Single-row callers can use
     * {@link #of(Long, Long, String, BigDecimal, String, String, Long)} and
     * the total will default to the primary row's major-unit amount scaled
     * back to cents.
     */
    public static CheckoutCompleted of(Long paymentId,
                                       Long userId,
                                       String stripeSessionId,
                                       BigDecimal amount,
                                       Integer totalAmountCents,
                                       String currency,
                                       String purpose,
                                       Long targetId) {
        return new CheckoutCompleted(
                UUID.randomUUID(), Instant.now(), 1,
                paymentId, userId, stripeSessionId, amount, totalAmountCents,
                currency, purpose, targetId);
    }

    /**
     * Backwards-compatible factory retained for single-row call sites and the
     * existing test catalogue. Defaults {@link #totalAmountCents} to the
     * primary row's major-unit {@code amount} re-scaled to minor units, which
     * is the correct value when there is exactly one Payment row in the
     * session. Do not use for bulk sessions — they must call the full factory.
     */
    public static CheckoutCompleted of(Long paymentId,
                                       Long userId,
                                       String stripeSessionId,
                                       BigDecimal amount,
                                       String currency,
                                       String purpose,
                                       Long targetId) {
        int derivedCents = amount.movePointRight(2).intValueExact();
        return of(paymentId, userId, stripeSessionId, amount,
                derivedCents, currency, purpose, targetId);
    }
}
