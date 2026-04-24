package com.dtached.event.domain.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Play-by-play event kinds (plan C.9 / #777, C.10 / #782). Stored as a
 * VARCHAR so the enum can grow without a migration.
 *
 * <p>Each value carries the point value applied to the scoring team when
 * the play is recorded. Non-scoring state changes (turnovers, penalties,
 * timeouts, period markers) carry {@code 0} — the score-after snapshot
 * on {@code game_play} still moves independently.
 *
 * <p>Format membership is encoded here so the validator (C.10) doesn't
 * need a second source of truth:
 * <ul>
 *   <li>{@code TWO_POINT} — 7v7 only (two-point conversion)</li>
 *   <li>{@code PAT} — 5v5 only (1-point conversion after TD)</li>
 *   <li>{@code SAFETY} — both formats</li>
 *   <li>Everything else — both formats</li>
 * </ul>
 */
public enum PlayType {
    TD(6),
    TWO_POINT(2),
    PAT(1),
    SAFETY(2),
    INT(0),
    SACK(0),
    FLAG_PULL(0),
    PENALTY(0),
    TIMEOUT(0),
    HALFTIME(0),
    FINAL(0);

    private static final Set<PlayType> SEVEN_V_SEVEN_ONLY = EnumSet.of(TWO_POINT);
    private static final Set<PlayType> FIVE_V_FIVE_ONLY = EnumSet.of(PAT);

    private final int pointValue;

    PlayType(int pointValue) {
        this.pointValue = pointValue;
    }

    public int getPointValue() {
        return pointValue;
    }

    /** True when this play is legal in 7v7 flag football. */
    public boolean isValidFor7v7() {
        return !FIVE_V_FIVE_ONLY.contains(this);
    }

    /** True when this play is legal in 5v5 girls flag. */
    public boolean isValidFor5v5() {
        return !SEVEN_V_SEVEN_ONLY.contains(this);
    }
}
