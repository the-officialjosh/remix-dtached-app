package com.dtached.player.domain.event;

import com.dtached.shared.domain.event.DomainEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Emitted when a {@code PlayerCard} is created or paid. Two lifecycle
 * moments share this event type, distinguished by {@link #status()}:
 * <ul>
 *   <li>{@code PENDING}   — card was just created alongside a new player.</li>
 *   <li>{@code ACTIVE}    — card has been marked active (membership approval).</li>
 *   <li>{@code PAID}      — card purchase has been fulfilled by Stripe.</li>
 * </ul>
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code MembershipAuditListener} — in-transaction: audit row (handles all 4 membership events).</li>
 *   <li>{@code MembershipNotificationListener} — AFTER_COMMIT async: notifies
 *       the player that their digital card is ready (only fires for ACTIVE/PAID statuses; see issue tracking missing publishes).</li>
 * </ul>
 *
 * @param eventId      idempotency identifier
 * @param occurredAt   when the card row was persisted
 * @param version      schema version
 * @param playerCardId id of the PlayerCard row
 * @param playerId     id of the owning Player
 * @param userId       id of the owning user (nullable for legacy rows)
 * @param cardNumber   human-readable card identifier, e.g. {@code PC-000123}
 * @param status       card lifecycle status
 *                     ({@code PENDING}, {@code ACTIVE}, {@code PAID})
 */
public record PlayerCardIssued(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long playerCardId,
        Long playerId,
        Long userId,
        String cardNumber,
        String status
) implements DomainEvent {

    public PlayerCardIssued {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(playerCardId, "playerCardId");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(status, "status");
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static PlayerCardIssued of(Long playerCardId,
                                      Long playerId,
                                      Long userId,
                                      String cardNumber,
                                      String status) {
        return new PlayerCardIssued(
                UUID.randomUUID(), Instant.now(), 1,
                playerCardId, playerId, userId, cardNumber, status);
    }
}
