package com.dtached.checkin.application.exception;

/**
 * Thrown by {@code CheckInStateTransition} when a caller attempts a move
 * forbidden by the H.8 state machine (e.g. approving an already-DENIED
 * row, flagging a CHECKED_IN row). Maps to HTTP 409 in the controller.
 */
public class IllegalCheckInTransitionException extends RuntimeException {

    public IllegalCheckInTransitionException(String message) {
        super(message);
    }
}
