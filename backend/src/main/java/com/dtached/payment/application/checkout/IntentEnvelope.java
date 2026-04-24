package com.dtached.payment.application.checkout;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Two-way bridge between {@link CheckoutIntent} variants and the
 * {@code Map<String,String>} metadata that Stripe echoes back on the
 * {@code checkout.session.completed} webhook.
 *
 * <p>Creation is symmetric with settlement: the same envelope is encoded into
 * Stripe metadata on {@link CheckoutOrchestrator#start}, then decoded by
 * {@link CheckoutOrchestrator#settle} to pick the right strategy. Without
 * this, the webhook path would duplicate the dispatch logic.</p>
 *
 * <p>Legacy (pre-C2) sessions only carry {@code payment_type}. To avoid losing
 * those flows, {@link #intentTypeFromMetadata} falls back to a best-effort
 * mapping from that string.</p>
 */
public final class IntentEnvelope {

    /** Metadata key for the sealed variant's simple name. New with C2. */
    public static final String KEY_INTENT_TYPE = "intent_type";

    /** Metadata key for the legacy {@code payment_type} (TEAM_ENTRY, …). */
    public static final String KEY_PAYMENT_TYPE = "payment_type";

    private IntentEnvelope() {}

    /**
     * Encode an intent + resolved acting-user id into the Stripe metadata map.
     * Metadata strings must be &le; 40 chars keys, &le; 500 chars values — the
     * minimal shape here fits comfortably.
     */
    public static Map<String, String> encode(CheckoutIntent intent, long actingUserId) {
        Map<String, String> md = new HashMap<>();
        md.put(KEY_INTENT_TYPE, intent.getClass().getSimpleName());
        md.put("user_id", Long.toString(actingUserId));

        switch (intent) {
            case CheckoutIntent.TeamEntry t -> {
                md.put(KEY_PAYMENT_TYPE, "TEAM_ENTRY");
                md.put("team_id", Long.toString(t.teamId()));
                md.put("event_registration_id", Long.toString(t.eventRegistrationId()));
            }
            case CheckoutIntent.PlayerCardSelf ignored ->
                md.put(KEY_PAYMENT_TYPE, "PLAYER_CARD_SELF");
            case CheckoutIntent.PlayerCardByCoach pc -> {
                md.put(KEY_PAYMENT_TYPE, "PLAYER_CARD_BY_COACH");
                md.put("player_id", Long.toString(pc.playerId()));
                md.put("paid_by", "TEAM");
            }
            case CheckoutIntent.PackageUpgrade pu -> {
                md.put(KEY_PAYMENT_TYPE, "PACKAGE_UPGRADE");
                md.put("team_id", Long.toString(pu.teamId()));
                md.put("event_registration_id", Long.toString(pu.eventRegistrationId()));
                md.put("new_package_id", Long.toString(pu.newPackageId()));
            }
            case CheckoutIntent.BulkCoach ignored ->
                md.put(KEY_PAYMENT_TYPE, "COACH_BULK");
            case CheckoutIntent.UniformRequestPayment u -> {
                md.put(KEY_PAYMENT_TYPE, "UNIFORM_REQUEST");
                md.put("uniform_request_id", Long.toString(u.uniformRequestId()));
            }
        }
        return md;
    }

    /**
     * Identify which intent class produced a given Stripe metadata bag. Used
     * by {@link CheckoutOrchestrator#settle} to route back to the right
     * strategy.
     *
     * <p>Prefers {@link #KEY_INTENT_TYPE} (new-world); falls back to
     * {@link #KEY_PAYMENT_TYPE} (legacy, pre-C2).</p>
     *
     * @return simple class name ("TeamEntry", "PlayerCardSelf", …) or empty
     */
    public static Optional<String> intentTypeFromMetadata(Map<String, String> md) {
        if (md == null) return Optional.empty();

        String explicit = md.get(KEY_INTENT_TYPE);
        if (explicit != null && !explicit.isBlank()) {
            return Optional.of(explicit);
        }

        String legacy = md.get(KEY_PAYMENT_TYPE);
        if (legacy == null) return Optional.empty();
        return switch (legacy) {
            // New-world (post-#377) sessions carry distinct types per payer.
            // Legacy (pre-#377) rows had "PLAYER_CARD" and were reclassified to
            // PLAYER_CARD_SELF by migration V63.  Both are handled here for any
            // surviving pre-migration sessions still in flight at deploy time.
            // The settle() path never calls this method — it dispatches via
            // paymentTypeFallback keyed on the Payment row's paymentType field.
            // This branch is for informational queries only.
            case "PLAYER_CARD_SELF",  "PLAYER_CARD" -> Optional.of("PlayerCardSelf");
            case "PLAYER_CARD_BY_COACH"              -> Optional.of("PlayerCardByCoach");
            case "TEAM_ENTRY", "PLAYER_EVENT_ENTRY"  -> Optional.of("TeamEntry");
            case "PACKAGE_UPGRADE"                   -> Optional.of("PackageUpgrade");
            case "COACH_BULK"                        -> Optional.of("BulkCoach");
            case "UNIFORM_REQUEST"                   -> Optional.of("UniformRequestPayment");
            default -> Optional.empty();
        };
    }
}
