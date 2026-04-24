package com.dtached.payment.application.checkout;

import java.util.List;
import java.util.Objects;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;

/**
 * Sealed command describing "the caller wants to start a Stripe checkout for
 * this purpose". The ONLY legal input to {@link CheckoutOrchestrator#start}.
 *
 * <p>Each variant carries exactly the payload its matching
 * {@link CheckoutStrategy} needs — compile-time exhaustiveness in the
 * orchestrator's registry lookup means adding a new checkout kind is 1 record
 * + 1 strategy bean, zero changes elsewhere.</p>
 *
 * <p>Actor identity is carried as the Spring Security principal name (email)
 * rather than a numeric user id — controllers pass {@code auth.getName()}
 * directly, strategies resolve it to a {@code User} once.</p>
 *
 * <p>RFC C2 (#331).</p>
 */
public sealed interface CheckoutIntent
        permits CheckoutIntent.TeamEntry,
                CheckoutIntent.PlayerCardSelf,
                CheckoutIntent.PlayerCardByCoach,
                CheckoutIntent.PackageUpgrade,
                CheckoutIntent.BulkCoach,
                CheckoutIntent.UniformRequestPayment {

    /** Email of the user initiating checkout. Resolved to a {@code User} inside the strategy. */
    String actorEmail();

    /**
     * Coach/manager paying a team's tournament entry via the package selected on
     * the registration.
     */
    record TeamEntry(
            String actorEmail,
            long teamId,
            long eventRegistrationId
    ) implements CheckoutIntent {
        public TeamEntry {
            validateActor(actorEmail);
        }
    }

    /** Player paying for their own Player Card. */
    record PlayerCardSelf(String actorEmail) implements CheckoutIntent {
        public PlayerCardSelf {
            validateActor(actorEmail);
        }
    }

    /** Coach/manager paying for a specific player's card. */
    record PlayerCardByCoach(
            String actorEmail,
            long playerId
    ) implements CheckoutIntent {
        public PlayerCardByCoach {
            validateActor(actorEmail);
        }
    }

    /**
     * Coach/manager upgrading an existing team registration to a higher-priced
     * package (charges the price difference only).
     */
    record PackageUpgrade(
            String actorEmail,
            long teamId,
            long eventRegistrationId,
            long newPackageId
    ) implements CheckoutIntent {
        public PackageUpgrade {
            validateActor(actorEmail);
        }
    }

    /**
     * Coach paying for multiple items in one Stripe session: any number of
     * player cards + any number of team-entry registrations. Either list may be
     * empty but not both (enforced at strategy level so the validation message
     * is localised).
     */
    record BulkCoach(
            String actorEmail,
            List<Long> playerCardPlayerIds,
            List<Long> eventRegistrationIds
    ) implements CheckoutIntent {
        public BulkCoach(String actorEmail,
                         List<Long> playerCardPlayerIds,
                         List<Long> eventRegistrationIds) {
            validateActor(actorEmail);
            this.actorEmail = actorEmail;
            this.playerCardPlayerIds = playerCardPlayerIds == null ? List.of() : List.copyOf(playerCardPlayerIds);
            this.eventRegistrationIds = eventRegistrationIds == null ? List.of() : List.copyOf(eventRegistrationIds);
        }
    }

    /**
     * Coach paying the quoted amount on a uniform request (issue #101). The
     * amount is dynamic (read from {@code UniformRequest.quoteAmountCents} at
     * resolve time) rather than a fixed pricing tier.
     */
    record UniformRequestPayment(
            String actorEmail,
            long uniformRequestId
    ) implements CheckoutIntent {
        public UniformRequestPayment {
            validateActor(actorEmail);
        }
    }

    // ─── shared guard ────────────────────────────────────────────────

    /**
     * Package-private so all record constructors can enforce the same rule
     * without duplicating the boilerplate in 5 places.
     */
    static void validateActor(String actorEmail) {
        Objects.requireNonNull(actorEmail, "actorEmail");
        if (actorEmail.isBlank()) {
            throw new IllegalArgumentException("actorEmail must not be blank");
        }
    }
}
