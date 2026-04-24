package com.dtached.event.domain.enums;

/**
 * Clock mutation verbs accepted by {@code PATCH /api/staff/games/{id}/clock}
 * (plan C.4 / #749). Server is authoritative — clients tell the server which
 * transition to apply, not the derived clock state.
 */
public enum ClockAction {
    /** Begin ticking from the current {@code clockSeconds}. */
    START,
    /** Stop ticking, preserve current {@code clockSeconds}. */
    PAUSE,
    /** Reset {@code clockSeconds} to the division's period duration. */
    RESET,
    /** Manually overwrite {@code clockSeconds} (e.g. set 0 at end of period). */
    SET
}
