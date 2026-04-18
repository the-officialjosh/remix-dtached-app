package com.dtached.auth.infrastructure.security;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Thrown when a confirmation or password-reset token is valid (i.e. exists in
 * the database) but is past its {@code expiresAt} timestamp.
 *
 * <h3>Why HTTP 410 Gone</h3>
 * <p>410 Gone is the semantically correct status for a resource that
 * <em>existed</em> and was valid at some point, but has since been
 * intentionally expired and is no longer available. That precisely matches
 * the behavior of a one-shot confirmation/reset token: it was minted with a
 * known expiry, the server honored it within that window, and after expiry
 * the token is dead and can never be revived — the client must request a
 * fresh one via {@code /auth/resend-confirmation} or
 * {@code /auth/forgot-password}.</p>
 *
 * <h3>Client contract</h3>
 * <p>410 from any token-consuming endpoint
 * ({@code /auth/confirm}, {@code /auth/reset-password}) means
 * <em>"the token was valid but has expired; the user must request a new one."</em>
 * Clients should surface a message prompting the user to request a fresh
 * token — they should not retry with the same token.</p>
 *
 * <h3>Distinct from 400 and 404</h3>
 * <ul>
 *   <li><b>400 Bad Request</b> — the token is malformed, missing, or fails
 *       input validation (wrong length, non-UUID format, etc.). This is a
 *       client bug; a valid-but-expired token is not a client bug.</li>
 *   <li><b>404 Not Found</b> — the token string has never existed in our
 *       database. Emitted via {@link InvalidTokenException}.</li>
 *   <li><b>410 Gone</b> (this exception) — the token existed and was valid,
 *       but its expiry window has passed.</li>
 * </ul>
 *
 * <p>Mapped through {@link com.dtached.config.GlobalExceptionHandler} via the
 * {@link ResponseStatusException} handler, which preserves the status code
 * carried here.</p>
 */
public class TokenExpiredException extends ResponseStatusException {

    public TokenExpiredException(String reason) {
        super(HttpStatus.GONE, reason);
    }
}
