package com.dtached.player.domain.enums;

/**
 * Lifecycle states for a {@code profile_review} row (issue #790, F.10).
 *
 * <p>State machine — only PENDING rows are admin-actionable; APPROVED /
 * REJECTED / CHANGES_REQUESTED are terminal. Resubmissions create a new
 * PENDING row rather than mutating an existing terminal one, preserving the
 * audit trail.
 */
public enum ProfileReviewStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CHANGES_REQUESTED
}
