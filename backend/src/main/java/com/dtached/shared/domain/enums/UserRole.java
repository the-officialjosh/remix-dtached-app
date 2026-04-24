package com.dtached.shared.domain.enums;

public enum UserRole {
    ADMIN,
    STAFF,
    COACH,
    /**
     * @deprecated Folded into {@link #COACH} by migration V85 / issue #838.
     *             All existing TEAM_MANAGER users were backfilled to COACH.
     *             Enum value retained for historical record resolution until M.6.
     *             Removal scheduled for M.6.
     */
    @Deprecated(since = "tournament-v2", forRemoval = true)
    TEAM_MANAGER,
    PLAYER
}
