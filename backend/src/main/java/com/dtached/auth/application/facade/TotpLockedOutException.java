package com.dtached.auth.application.facade;

import org.springframework.security.authentication.BadCredentialsException;

/**
 * Signals that the per-user TOTP failure counter (#357) has reached the
 * threshold — the pending-auth session is invalidated and the user must
 * start the login flow over from scratch (password + TOTP).
 *
 * <p>Extends {@link BadCredentialsException} (not {@code LockedException})
 * because (a) existing Spring Security event infrastructure keys on the
 * BadCredentials event class for failed-attempt bookkeeping, and (b) the
 * account itself is NOT locked — the only thing invalidated is the
 * transient pending-auth JWT. Callers that need to distinguish this
 * specific flavour should {@code instanceof} check at the facade layer
 * rather than parse the message.
 */
public class TotpLockedOutException extends BadCredentialsException {

    public TotpLockedOutException(String message) {
        super(message);
    }
}
