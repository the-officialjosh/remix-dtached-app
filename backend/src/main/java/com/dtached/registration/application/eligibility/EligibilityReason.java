package com.dtached.registration.application.eligibility;

/**
 * Reasons a player may be ineligible to register for an event (#881 H.10).
 *
 * <p>Each reason is a machine-stable identifier — frontend maps it to a
 * localized string via {@code t('eligibility.reason.*')}. New reasons must be
 * additive so existing UIs keep rendering older tokens correctly.</p>
 */
public enum EligibilityReason {

    /** The event is not in {@code PUBLISHED} state. */
    EVENT_NOT_PUBLISHED,

    /** Player's active card tier is below the event's {@code required_card_tier}. */
    CARD_TIER_INSUFFICIENT,

    /** A {@code player_event_registration} already exists for this (player, event). */
    DUPLICATE_REGISTRATION,

    /** Player record could not be found — most likely a stale id. */
    PLAYER_NOT_FOUND,

    /** Event record could not be found. */
    EVENT_NOT_FOUND,

    /**
     * Player has an existing registration for this event whose
     * {@code payment_status} is not {@code COMPLETED} — they must finish
     * paying before starting a new registration attempt.
     */
    PAYMENT_OUTSTANDING
}
