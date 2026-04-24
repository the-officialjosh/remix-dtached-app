package com.dtached.event.domain.enums;

/**
 * Tiebreaker dimensions applied (in order) by
 * {@code StandingsService.computeSeeds} when two teams have the same record.
 *
 * <p>{@link #COIN_FLIP} is the deterministic terminal tiebreaker: a hash over
 * team ids + event id so the order is reproducible across recompute runs.
 *
 * <p>Issue #740 — Tournament v2 B.3.
 */
public enum TiebreakerType {
    HEAD_TO_HEAD,
    POINT_DIFFERENTIAL,
    POINTS_FOR,
    COIN_FLIP
}
