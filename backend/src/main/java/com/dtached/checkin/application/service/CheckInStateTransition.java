package com.dtached.checkin.application.service;

import com.dtached.checkin.application.exception.IllegalCheckInTransitionException;
import com.dtached.checkin.domain.entity.CheckInStatus;

/**
 * Guards for the H.8 check-in state machine.
 *
 * <pre>
 *   PENDING  --approve--> CHECKED_IN
 *   PENDING  --deny----->  DENIED
 *   PENDING  --flag----->  FLAGGED
 *   FLAGGED  --approve--> CHECKED_IN
 *   FLAGGED  --deny----->  DENIED
 * </pre>
 *
 * <p>CHECKED_IN and DENIED are terminal for explicit calls. Callers that want
 * idempotent approve-twice semantics must check {@code current == CHECKED_IN}
 * before invoking {@link #verifyCanApprove(CheckInStatus)}.
 */
public final class CheckInStateTransition {

    private CheckInStateTransition() {
        // static helpers only
    }

    /**
     * Allowed when {@code current} is PENDING or FLAGGED. Throws otherwise —
     * the CHECKED_IN idempotent case is handled by the caller before this call.
     */
    public static void verifyCanApprove(CheckInStatus current) {
        if (current == CheckInStatus.PENDING || current == CheckInStatus.FLAGGED) {
            return;
        }
        throw new IllegalCheckInTransitionException(
                "Cannot approve a check-in in state " + current);
    }

    /** Allowed when {@code current} is PENDING or FLAGGED. Throws otherwise. */
    public static void verifyCanDeny(CheckInStatus current) {
        if (current == CheckInStatus.PENDING || current == CheckInStatus.FLAGGED) {
            return;
        }
        throw new IllegalCheckInTransitionException(
                "Cannot deny a check-in in state " + current);
    }

    /** Allowed only from PENDING. Throws otherwise. */
    public static void verifyCanFlag(CheckInStatus current) {
        if (current == CheckInStatus.PENDING) {
            return;
        }
        throw new IllegalCheckInTransitionException(
                "Cannot flag a check-in in state " + current);
    }
}
