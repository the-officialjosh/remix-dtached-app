package com.dtached.shared.domain.enums;

/**
 * Per-event capability scope. Scopes are additive to {@link UserRole}: a user
 * can be a global COACH plus hold SCORER scope on one specific event without
 * gaining SCORER capability on other events.
 *
 * <p>Introduced in Wave 1 of the tournament v2 platform expansion to replace
 * the idea of adding a REFEREE UserRole — per-event scoping is finer-grained
 * and doesn't require granting the scope user any global capability.
 */
public enum UserEventScopeType {
    /** Full admin authority on the event (invited co-organizers). */
    ADMIN,
    /** May record live scores, clock, plays, and stats on this event. */
    SCORER,
    /** May check players in at the event gate via QR or manual search. */
    CHECKIN,
    /** May upload, tag, and publish media attached to this event. */
    MEDIA
}
