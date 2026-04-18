package com.dtached.registration.domain.value;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

/**
 * Sealed read-side view returned by {@link RegistrationService}.
 *
 * <p>Three concrete shapes:
 * <ul>
 *   <li>{@link TeamView} — a team registration a coach owns</li>
 *   <li>{@link IndividualView} — a solo player registration</li>
 *   <li>{@link TeamAssignedView} — a read-only slot created by a coach
 *       assigning the player to a team registration; the player doesn't own it</li>
 * </ul>
 *
 * <p>The {@link Kind} enum lets JSON consumers discriminate without {@code instanceof};
 * Jackson serializes it as a regular field. Internally, prefer pattern-matching:
 * <pre>{@code
 * switch (view) {
 *     case TeamView tv         -> ...;
 *     case IndividualView iv   -> ...;
 *     case TeamAssignedView ta -> ...;
 * }
 * }</pre>
 */
public sealed interface RegistrationView {

    Long id();
    Long eventId();
    String eventName();
    String status();
    String paymentStatus();
    String registeredAt();
    Kind kind();

    /** Discriminator for JSON consumers. */
    enum Kind { TEAM, INDIVIDUAL, TEAM_ASSIGNED }

    /**
     * A team registration owned by a coach.
     * Ownership implies the principal can mutate it via {@link RegistrationService}.
     */
    record TeamView(
            Long id,
            Long eventId,
            String eventName,
            String status,
            String paymentStatus,
            String registeredAt,
            Long teamId,
            String teamName,
            Long divisionId,
            String divisionName,
            Long packageId,
            String packageName,
            Boolean rosterLocked,
            Integer purchasedSlots,
            Integer paidSlots,
            BigDecimal packagePrice,
            List<Long> assignedPlayerIds
    ) implements RegistrationView {
        @Override @JsonProperty("kind") public Kind kind() { return Kind.TEAM; }
    }

    /**
     * A solo (player-driven) registration.
     */
    record IndividualView(
            Long id,
            Long eventId,
            String eventName,
            String status,
            String paymentStatus,
            String registeredAt,
            Long userId,
            String userName,
            Long divisionId,
            String divisionName,
            Long packageId,
            String packageName,
            String jerseySize,
            String shortsSize,
            String teamName,
            String category,
            Boolean hasTeam,
            String videoUrl,
            String notes
    ) implements RegistrationView {
        @Override @JsonProperty("kind") public Kind kind() { return Kind.INDIVIDUAL; }
    }

    /**
     * A read-only view representing the player's slot inside a coach-owned team registration.
     * Not mutable — the player cannot update, transition, or cancel it.
     */
    record TeamAssignedView(
            Long id,
            Long eventId,
            String eventName,
            String status,
            String paymentStatus,
            String registeredAt,
            Long teamId,
            String teamName,
            Long divisionId,
            String divisionName
    ) implements RegistrationView {
        @Override @JsonProperty("kind") public Kind kind() { return Kind.TEAM_ASSIGNED; }
    }
}
