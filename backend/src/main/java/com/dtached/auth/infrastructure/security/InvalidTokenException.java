package com.dtached.auth.infrastructure.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Thrown when a confirmation or password-reset token is syntactically present
 * but does not match any live token in the database.
 *
 * <p>Mapped to HTTP 400 Bad Request by
 * {@link com.dtached.config.GlobalExceptionHandler} via
 * {@link ResponseStatusException}.</p>
 */
public class InvalidTokenException extends ResponseStatusException {

    public InvalidTokenException(String reason) {
        super(HttpStatus.BAD_REQUEST, reason);
    }
}
