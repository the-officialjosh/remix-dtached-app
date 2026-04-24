package com.dtached.checkin.domain.entity;

/**
 * Canonical reasons a {@code FLAGGED} check-in may be resolved (issue #855 H.8).
 *
 * <p>Persisted on {@link EventCheckIn#getResolvedReason()} when a staffer moves a
 * flagged row into {@link CheckInStatus#CHECKED_IN} or {@link CheckInStatus#DENIED}.
 */
public enum CheckInResolveReason {
    PAYMENT_PENDING,
    CARD_REQUIRED,
    DUPLICATE_TEAM,
    ADMIN_OVERRIDE,
    NOT_ON_ROSTER
}
