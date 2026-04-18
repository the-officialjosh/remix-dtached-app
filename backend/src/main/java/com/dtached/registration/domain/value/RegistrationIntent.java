package com.dtached.registration.domain.value;

import java.util.List;
import java.util.Objects;

/**
 * Sealed intent for event registration.
 *
 * <p>One of two shapes:
 * <ul>
 *   <li>{@link TeamIntent} — a coach registers a team and optionally assigns player IDs</li>
 *   <li>{@link IndividualIntent} — a player self-registers (possibly as a free agent)</li>
 * </ul>
 *
 * <p>Sealed so {@link RegistrationService} can dispatch via exhaustive pattern match.
 * Adding a new variant (e.g. {@code FreeAgentIntent}) is a compile-time task —
 * every {@code switch} in the codebase must handle it.
 */
public sealed interface RegistrationIntent {

    /** ID of the event to register for. */
    Long eventId();

    /** Optional ID of the package (tier) selected, may be {@code null}. */
    Long packageId();

    /** Optional ID of the division within the event, may be {@code null}. */
    Long divisionId();

    /** Optional free-text notes attached to the registration, may be {@code null}. */
    String notes();

    /**
     * A coach-driven team registration.
     *
     * @param eventId             event being registered for (required)
     * @param teamId              team being registered (required)
     * @param packageId           selected package (optional; validated as TEAM-scoped)
     * @param divisionId          selected division (optional)
     * @param assignedPlayerIds   player IDs on the roster at registration time
     * @param purchasedSlots      legacy slot count for pre-package pricing
     * @param notes               optional free-text notes
     */
    record TeamIntent(
            Long eventId,
            Long teamId,
            Long packageId,
            Long divisionId,
            List<Long> assignedPlayerIds,
            Integer purchasedSlots,
            String notes
    ) implements RegistrationIntent {
        public TeamIntent {
            Objects.requireNonNull(assignedPlayerIds, "assignedPlayerIds cannot be null (use empty list)");
        }
    }

    /**
     * A solo (player-driven) registration.
     *
     * @param eventId     event being registered for (required)
     * @param packageId   selected package (optional; validated as PLAYER-scoped)
     * @param divisionId  selected division (optional)
     * @param jerseySize  T-shirt size
     * @param shortsSize  shorts size
     * @param teamName    preferred team name if hasTeam
     * @param category    player category (e.g. SKILLS, COMPETITIVE)
     * @param hasTeam     whether the player already has a team
     * @param videoUrl    optional highlight reel URL
     * @param notes       optional free-text notes
     */
    record IndividualIntent(
            Long eventId,
            Long packageId,
            Long divisionId,
            String jerseySize,
            String shortsSize,
            String teamName,
            String category,
            Boolean hasTeam,
            String videoUrl,
            String notes
    ) implements RegistrationIntent {}
}
