package com.dtached.auth.domain.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Thrown when an email-confirmation resend is requested for a user whose email
 * address is already confirmed.
 *
 * <p>Mapped to HTTP 409 Conflict by
 * {@link com.dtached.config.GlobalExceptionHandler} via
 * {@link ResponseStatusException}.</p>
 */
public class EmailAlreadyVerifiedException extends ResponseStatusException {

    public EmailAlreadyVerifiedException(String reason) {
        super(HttpStatus.CONFLICT, reason);
    }
}
