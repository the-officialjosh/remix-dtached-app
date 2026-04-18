package com.dtached.auth.domain.exception;

import com.dtached.auth.domain.entity.User;
/**
 * Thrown when a required {@code User} cannot be found by email or id.
 *
 * <p>Mapped to HTTP 404 Not Found by
 * {@link com.dtached.config.GlobalExceptionHandler}.</p>
 */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String message) {
        super(message);
    }

    public UserNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
