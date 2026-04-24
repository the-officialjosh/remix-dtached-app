package com.dtached.event.application.event;

/**
 * Published by {@code GameStatusTransitionService} after a game transitions to
 * a terminal result status (FINAL or FORFEIT). Listeners should not perform
 * work that must block the state-transition transaction — published events are
 * delivered after commit so downstream failures cannot roll back the game
 * finalization.
 *
 * <p>Carries IDs only (not entities) so listeners can load them in their own
 * transaction and avoid lazy-loading issues across sessions.
 *
 * <p>Issue #791 — Tournament v2 B.13.
 *
 * @param gameId  the transitioned game's id
 * @param eventId the tournament event's id (may be null if the game had none)
 * @param status  the terminal status the game landed in (FINAL or FORFEIT)
 */
public record GameFinalizedEvent(Long gameId, Long eventId, String status) {}
