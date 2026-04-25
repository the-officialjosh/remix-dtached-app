package com.dtached.event.domain.event;

import java.time.LocalDateTime;

/**
 * Fired after a game's score or status changes. {@code lastUpdatedAt}
 * lets subscribers (SSE stream, caches) drop stale notifications without
 * refetching. Published from the score/transition write paths; subscribed
 * in the C.14 SSE endpoint.
 */
public record GameUpdatedEvent(Long gameId, LocalDateTime lastUpdatedAt) {
}
