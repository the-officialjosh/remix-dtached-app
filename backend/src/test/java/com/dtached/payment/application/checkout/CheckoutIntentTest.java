package com.dtached.payment.application.checkout;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for {@link CheckoutIntent} — sealed, enumerates the 5 live checkout
 * flows: team-entry, player-card (self + coach paid), package upgrade, bulk
 * coach.
 */
class CheckoutIntentTest {

    @Test
    void teamEntryIntentHoldsActorAndTeamAndRegistration() {
        var intent = new CheckoutIntent.TeamEntry("coach@test.com", 7L, 100L);

        assertThat(intent.actorEmail()).isEqualTo("coach@test.com");
        assertThat(intent.teamId()).isEqualTo(7L);
        assertThat(intent.eventRegistrationId()).isEqualTo(100L);
    }

    @Test
    void playerCardSelfIntentHoldsOnlyActor() {
        var intent = new CheckoutIntent.PlayerCardSelf("player@test.com");

        assertThat(intent.actorEmail()).isEqualTo("player@test.com");
    }

    @Test
    void playerCardByCoachIntentHoldsActorAndPlayerId() {
        var intent = new CheckoutIntent.PlayerCardByCoach("coach@test.com", 42L);

        assertThat(intent.actorEmail()).isEqualTo("coach@test.com");
        assertThat(intent.playerId()).isEqualTo(42L);
    }

    @Test
    void packageUpgradeIntentHoldsTeamRegistrationAndNewPackage() {
        var intent = new CheckoutIntent.PackageUpgrade("coach@test.com", 7L, 100L, 30L);

        assertThat(intent.actorEmail()).isEqualTo("coach@test.com");
        assertThat(intent.teamId()).isEqualTo(7L);
        assertThat(intent.eventRegistrationId()).isEqualTo(100L);
        assertThat(intent.newPackageId()).isEqualTo(30L);
    }

    @Test
    void bulkCoachIntentHoldsActorAndPlayerCardAndEventEntryLists() {
        var intent = new CheckoutIntent.BulkCoach(
                "coach@test.com",
                List.of(11L, 12L),
                List.of(200L));

        assertThat(intent.actorEmail()).isEqualTo("coach@test.com");
        assertThat(intent.playerCardPlayerIds()).containsExactly(11L, 12L);
        assertThat(intent.eventRegistrationIds()).containsExactly(200L);
    }

    @Test
    void bulkCoachNormalizesNullListsToEmpty() {
        var intent = new CheckoutIntent.BulkCoach("coach@test.com", null, null);

        assertThat(intent.playerCardPlayerIds()).isEmpty();
        assertThat(intent.eventRegistrationIds()).isEmpty();
    }

    @Test
    void intentRecordsRejectNullActorEmail() {
        assertThrows(NullPointerException.class,
                () -> new CheckoutIntent.PlayerCardSelf(null));
        assertThrows(NullPointerException.class,
                () -> new CheckoutIntent.TeamEntry(null, 1L, 1L));
    }

    @Test
    void intentRecordsRejectBlankActorEmail() {
        assertThrows(IllegalArgumentException.class,
                () -> new CheckoutIntent.PlayerCardSelf(""));
        assertThrows(IllegalArgumentException.class,
                () -> new CheckoutIntent.PlayerCardSelf("   "));
    }
}
