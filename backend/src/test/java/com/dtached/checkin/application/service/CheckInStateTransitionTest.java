package com.dtached.checkin.application.service;

import com.dtached.checkin.application.exception.IllegalCheckInTransitionException;
import com.dtached.checkin.domain.entity.CheckInStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Guards for the H.8 state machine (issue #866). Asserts every legal move
 * passes and every illegal move throws {@link IllegalCheckInTransitionException}.
 */
class CheckInStateTransitionTest {

    @Test
    void verifyCanApprove_allowsPendingAndFlagged() {
        assertThatCode(() -> CheckInStateTransition.verifyCanApprove(CheckInStatus.PENDING))
                .doesNotThrowAnyException();
        assertThatCode(() -> CheckInStateTransition.verifyCanApprove(CheckInStatus.FLAGGED))
                .doesNotThrowAnyException();
    }

    @Test
    void verifyCanApprove_rejectsCheckedInAndDenied() {
        // CHECKED_IN is handled as an idempotent no-op by the caller; this helper
        // is strict and throws when invoked directly.
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanApprove(CheckInStatus.CHECKED_IN))
                .isInstanceOf(IllegalCheckInTransitionException.class);
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanApprove(CheckInStatus.DENIED))
                .isInstanceOf(IllegalCheckInTransitionException.class);
    }

    @Test
    void verifyCanDeny_allowsPendingAndFlagged() {
        assertThatCode(() -> CheckInStateTransition.verifyCanDeny(CheckInStatus.PENDING))
                .doesNotThrowAnyException();
        assertThatCode(() -> CheckInStateTransition.verifyCanDeny(CheckInStatus.FLAGGED))
                .doesNotThrowAnyException();
    }

    @Test
    void verifyCanDeny_rejectsTerminalStates() {
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanDeny(CheckInStatus.CHECKED_IN))
                .isInstanceOf(IllegalCheckInTransitionException.class);
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanDeny(CheckInStatus.DENIED))
                .isInstanceOf(IllegalCheckInTransitionException.class);
    }

    @Test
    void verifyCanFlag_onlyFromPending() {
        assertThatCode(() -> CheckInStateTransition.verifyCanFlag(CheckInStatus.PENDING))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanFlag(CheckInStatus.FLAGGED))
                .isInstanceOf(IllegalCheckInTransitionException.class);
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanFlag(CheckInStatus.CHECKED_IN))
                .isInstanceOf(IllegalCheckInTransitionException.class);
        assertThatThrownBy(() -> CheckInStateTransition.verifyCanFlag(CheckInStatus.DENIED))
                .isInstanceOf(IllegalCheckInTransitionException.class);
    }
}
