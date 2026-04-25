package com.dtached.event.domain.exception;

import com.dtached.event.domain.enums.GameStatus;

public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(GameStatus from, GameStatus to, String reason) {
        super(String.format("Cannot transition from %s to %s: %s", from, to, reason));
    }
}
