package com.dtached.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Thrown when a confirmation or password-reset token is valid but past its
 * expiry time.
 *
 * <p>Mapped to HTTP 410 Gone by
 * {@link com.dtached.config.GlobalExceptionHandler} via
 * {@link ResponseStatusException}. 410 communicates "this was valid once but
 * is permanently gone" — cleaner than 400 for client-side retry logic.</p>
 */
public class TokenExpiredException extends ResponseStatusException {

    public TokenExpiredException(String reason) {
        super(HttpStatus.GONE, reason);
    }
}
