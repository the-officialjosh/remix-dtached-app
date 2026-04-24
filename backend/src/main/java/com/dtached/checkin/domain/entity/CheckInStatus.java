package com.dtached.checkin.domain.entity;

/**
 * Status of a per-event, per-player check-in row (issue #855 H.7).
 *
 * <ul>
 *   <li>{@code PENDING} — row created but operator has not yet committed a decision.</li>
 *   <li>{@code CHECKED_IN} — player cleared to play.</li>
 *   <li>{@code FLAGGED} — held for admin review (payment, card, roster, etc).</li>
 *   <li>{@code DENIED} — final refusal; player may not play this event.</li>
 * </ul>
 */
public enum CheckInStatus {
    PENDING,
    CHECKED_IN,
    FLAGGED,
    DENIED
}
