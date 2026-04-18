package com.dtached.team.domain.event;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import com.dtached.shared.domain.event.DomainEvent;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerCard;

/**
 * Emitted when a user requests to join a team as a player — the {@code Player}
 * row has been saved with {@code PENDING_APPROVAL} status and the
 * {@code PlayerCard} placeholder has been created. Division assignments (still
 * in {@code PENDING}) are attached via {@link #divisionIds()}.
 *
 * <p><b>Known listeners</b>:
 * <ul>
 *   <li>{@code MembershipAuditListener} — in-transaction: audit row
 *       {@code PLAYERS / JOIN_REQUEST}.</li>
 *   <li>{@code MembershipNotificationListener} — AFTER_COMMIT async: notifies
 *       the head coach that a new join request has arrived.</li>
 * </ul>
 *
 * @param eventId            idempotency identifier
 * @param occurredAt         when the join request was persisted
 * @param version            schema version
 * @param playerId           database id of the new Player row
 * @param userId             id of the user who joined
 * @param teamId             id of the joined team
 * @param teamName           display name of the team
 * @param userEmail          login email of the joining user
 * @param playerDisplayName  human-readable name of the joining player (first + last);
 *                           used in notification bodies to avoid PII exposure in SMS/push
 * @param divisionIds        pending division assignment ids (immutable copy)
 */
public record PlayerJoinedTeam(
        UUID eventId,
        Instant occurredAt,
        int version,
        Long playerId,
        Long userId,
        Long teamId,
        String teamName,
        String userEmail,
        String playerDisplayName,
        List<Long> divisionIds
) implements DomainEvent {

    public PlayerJoinedTeam {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(teamId, "teamId");
        Objects.requireNonNull(teamName, "teamName");
        Objects.requireNonNull(userEmail, "userEmail");
        // Defensive copy for record immutability — divisionIds defaults to empty list.
        divisionIds = divisionIds == null ? List.of() : List.copyOf(divisionIds);
    }

    /** Stamp {@link #eventId}, {@link #occurredAt}, and {@link #version}. */
    public static PlayerJoinedTeam of(Long playerId,
                                      Long userId,
                                      Long teamId,
                                      String teamName,
                                      String userEmail,
                                      String playerDisplayName,
                                      List<Long> divisionIds) {
        return new PlayerJoinedTeam(
                UUID.randomUUID(), Instant.now(), 1,
                playerId, userId, teamId, teamName, userEmail, playerDisplayName, divisionIds);
    }
}
