package com.dtached.checkin.application.exception;

/**
 * Thrown by {@code EventCheckInService.recordCheckIn} when a row already exists
 * for the supplied (eventId, playerId) pair. Maps to HTTP 409 in the controller.
 */
public class DuplicateCheckInException extends RuntimeException {

    public DuplicateCheckInException(String message) {
        super(message);
    }
}
