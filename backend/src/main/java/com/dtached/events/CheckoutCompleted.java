package com.dtached.events;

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
 * @param amount           amount in major units (e.g. CAD dollars)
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
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(purpose, "purpose");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static CheckoutCompleted of(Long paymentId,
                                       Long userId,
                                       String stripeSessionId,
                                       BigDecimal amount,
                                       String currency,
                                       String purpose,
                                       Long targetId) {
        return new CheckoutCompleted(
                UUID.randomUUID(), Instant.now(), 1,
                paymentId, userId, stripeSessionId, amount, currency, purpose, targetId);
    }
}
