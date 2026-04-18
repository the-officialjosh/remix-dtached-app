package com.dtached.payment.application.checkout;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Round-trips a {@link CheckoutIntent} through the {@code String → String}
 * Stripe-session metadata shape. The webhook path reads the metadata back and
 * uses {@link IntentEnvelope#intentTypeFromMetadata} to pick the right
 * strategy for settlement.
 */
class IntentEnvelopeTest {

    @Test
    void teamEntryIntentEncodesPaymentType() {
        var intent = new CheckoutIntent.TeamEntry("coach@test.com", 7L, 100L);

        Map<String, String> md = IntentEnvelope.encode(intent, 1L);

        assertThat(md)
                .containsEntry("intent_type", "TeamEntry")
                .containsEntry("payment_type", "TEAM_ENTRY")
                .containsEntry("user_id", "1")
                .containsEntry("team_id", "7")
                .containsEntry("event_registration_id", "100");
    }

    @Test
    void playerCardSelfIntentEncodesPaymentType() {
        var intent = new CheckoutIntent.PlayerCardSelf("player@test.com");

        Map<String, String> md = IntentEnvelope.encode(intent, 42L);

        assertThat(md)
                .containsEntry("intent_type", "PlayerCardSelf")
                .containsEntry("payment_type", "PLAYER_CARD_SELF")
                .containsEntry("user_id", "42");
    }

    @Test
    void playerCardByCoachIntentEncodesPayerFlag() {
        var intent = new CheckoutIntent.PlayerCardByCoach("coach@test.com", 42L);

        Map<String, String> md = IntentEnvelope.encode(intent, 7L);

        assertThat(md)
                .containsEntry("intent_type", "PlayerCardByCoach")
                .containsEntry("payment_type", "PLAYER_CARD_BY_COACH")
                .containsEntry("user_id", "7")
                .containsEntry("player_id", "42")
                .containsEntry("paid_by", "TEAM");
    }

    @Test
    void packageUpgradeIncludesNewPackageId() {
        var intent = new CheckoutIntent.PackageUpgrade("coach@test.com", 7L, 100L, 30L);

        Map<String, String> md = IntentEnvelope.encode(intent, 1L);

        assertThat(md)
                .containsEntry("intent_type", "PackageUpgrade")
                .containsEntry("payment_type", "PACKAGE_UPGRADE")
                .containsEntry("new_package_id", "30");
    }

    @Test
    void bulkCoachEncodesCompositeMarker() {
        var intent = new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L, 12L), List.of(200L));

        Map<String, String> md = IntentEnvelope.encode(intent, 7L);

        assertThat(md)
                .containsEntry("intent_type", "BulkCoach")
                .containsEntry("payment_type", "COACH_BULK");
    }

    @Test
    void intentTypeFromMetadataRecognisesEncodedValue() {
        Map<String, String> md = Map.of("intent_type", "TeamEntry");

        Optional<String> kind = IntentEnvelope.intentTypeFromMetadata(md);

        assertThat(kind).contains("TeamEntry");
    }

    @Test
    void intentTypeFallsBackToPaymentType() {
        // Legacy sessions created before RFC C2 only carry payment_type.
        // Pre-#377 rows had "PLAYER_CARD" (reclassified to PLAYER_CARD_SELF by V62 migration).
        // Both the new distinct type and the legacy value map to "PlayerCardSelf".
        Map<String, String> mdLegacy = Map.of("payment_type", "PLAYER_CARD");
        assertThat(IntentEnvelope.intentTypeFromMetadata(mdLegacy)).contains("PlayerCardSelf");

        Map<String, String> mdSelf = Map.of("payment_type", "PLAYER_CARD_SELF");
        assertThat(IntentEnvelope.intentTypeFromMetadata(mdSelf)).contains("PlayerCardSelf");

        Map<String, String> mdByCoach = Map.of("payment_type", "PLAYER_CARD_BY_COACH");
        assertThat(IntentEnvelope.intentTypeFromMetadata(mdByCoach)).contains("PlayerCardByCoach");
    }

    @Test
    void intentTypeReturnsEmptyForUnknownMetadata() {
        assertThat(IntentEnvelope.intentTypeFromMetadata(Map.of()))
                .isEmpty();
        assertThat(IntentEnvelope.intentTypeFromMetadata(null))
                .isEmpty();
    }

    @Test
    void legacyPaymentTypeMapping() {
        // "TEAM_ENTRY" → team-entry family
        assertThat(IntentEnvelope.intentTypeFromMetadata(Map.of("payment_type", "TEAM_ENTRY")))
                .contains("TeamEntry");
        assertThat(IntentEnvelope.intentTypeFromMetadata(Map.of("payment_type", "PACKAGE_UPGRADE")))
                .contains("PackageUpgrade");
        assertThat(IntentEnvelope.intentTypeFromMetadata(Map.of("payment_type", "COACH_BULK")))
                .contains("BulkCoach");
        // "PLAYER_EVENT_ENTRY" is legacy; fall back generically to TeamEntry
        // so the settlement path doesn't crash on historical rows.
        assertThat(IntentEnvelope.intentTypeFromMetadata(Map.of("payment_type", "PLAYER_EVENT_ENTRY")))
                .contains("TeamEntry");
    }
}
