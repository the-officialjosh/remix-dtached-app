package com.dtached.auth.application.facade;

/**
 * Thrown when Spring Security's {@code AuthenticationManager} returns a token
 * that does not implement {@link com.dtached.auth.infrastructure.token.FacadeAuthenticationToken}.
 *
 * <p>This is a programming error, not a credential failure: every registered
 * {@code AuthenticationProvider} MUST return a {@code FacadeAuthenticationToken}
 * subclass so the facade can read the {@code AuthMethod} and {@code AuthContext}.
 * Hitting this exception means a new provider was added without the marker
 * interface — the login pipeline would otherwise silently stamp audit rows with
 * {@code AuthMethod.PASSWORD} regardless of the actual credential type.
 *
 * <p>Extends {@link RuntimeException} rather than {@link IllegalStateException}
 * so the {@code GlobalExceptionHandler} maps it to HTTP 500 with a generic
 * message (via the {@code RuntimeException} handler) instead of leaking the
 * internal class name through the {@code IllegalStateException}→409 path.
 */
public class AuthProviderMisregistrationException extends RuntimeException {

    public AuthProviderMisregistrationException(String message) {
        super(message);
    }
}
