package com.dtached.payment.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted after a {@link CheckoutCompleted} has been fanned out per payment —
 * the downstream side effect of the payment (registration entry, player card
 * activation, package upgrade) is already persisted in the same transaction.
 *
 * <p>This is the event listeners use to trigger <i>external</i> side effects
 * (receipts, push notifications) keyed by the specific fulfilment, not the raw
 * checkout session.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code PaymentAuditListener} — in-transaction: audit row
 *       {@code PAYMENT / FULFILLED}.</li>
 *   <li>{@code PaymentEmailListener} — AFTER_COMMIT async: receipt email.</li>
 *   <li>{@code PaymentNotificationListener} — AFTER_COMMIT async: in-app notification.</li>
 * </ul>
 *
 * @param eventId     idempotency identifier
 * @param occurredAt  when the payment was flipped to COMPLETED
 * @param version     schema version
 * @param paymentId   id of the fulfilled Payment row
 * @param userId      user that owns the payment (may be null for legacy rows)
 * @param paymentType {@code PLAYER_CARD_SELF}, {@code PLAYER_CARD_BY_COACH}, {@code TEAM_ENTRY},
 *                    {@code PLAYER_EVENT_ENTRY}, {@code PACKAGE_UPGRADE}
 * @param amountCents amount in minor units (cents); matches the Payment row
 * @param currency    ISO-4217 currency code
 * @param targetId    id of the downstream entity that was fulfilled
 *                    (registration / player card / player). Nullable when the
 *                    payment is not tied to a specific target (legacy rows).
 */
public record PaymentFulfilled(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long paymentId,
        Long userId,
        String paymentType,
        Integer amountCents,
        String currency,
        Long targetId
) implements DomainEvent {

    public PaymentFulfilled {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(paymentType, "paymentType");
        Objects.requireNonNull(amountCents, "amountCents");
        Objects.requireNonNull(currency, "currency");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static PaymentFulfilled of(Long paymentId,
                                      Long userId,
                                      String paymentType,
                                      Integer amountCents,
                                      String currency,
                                      Long targetId) {
        return new PaymentFulfilled(
                UUID.randomUUID(), Instant.now(), 1,
                paymentId, userId, paymentType, amountCents, currency, targetId);
    }
}
