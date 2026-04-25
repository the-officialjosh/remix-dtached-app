package com.dtached.media.domain.entity;

/**
 * Optional semantic tag on a {@link PlayerHighlight}. Nullable in DB —
 * highlights without a specific label are valid.
 */
public enum HighlightLabel {
    GAME_WINNER,
    DEFENSIVE_STAND,
    ASSIST,
    TOUCHDOWN,
    INTERCEPTION,
    BIG_HIT,
    CLUTCH_PLAY,
    OTHER
}
