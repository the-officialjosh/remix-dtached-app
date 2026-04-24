package com.dtached.checkin.application.exception;

/**
 * Thrown when a resolve operation targets a check-in id that does not exist
 * (or was soft-deleted). Maps to HTTP 404 in the resolve controller.
 */
public class CheckInNotFoundException extends RuntimeException {

    public CheckInNotFoundException(String message) {
        super(message);
    }
}
