package com.dtached.event.domain.enums;

/**
 * Play-by-play event kinds (plan C.9 / #777). The stored column is a
 * VARCHAR so this enum can grow without a migration. Plan C.10 (#782)
 * adds per-format validation (7v7 vs 5v5 allowed subsets) and the
 * corresponding scorer-facing translations — do not reshape this enum
 * ahead of that work.
 */
public enum PlayType {
    TD,
    PAT_1,
    PAT_2,
    SAFETY,
    INT,
    SACK,
    FLAG_PULL,
    PENALTY,
    TIMEOUT,
    HALFTIME,
    PERIOD_END,
    FINAL
}
