package com.dtached.auth.application.facade;

import com.dtached.auth.api.response.AuthResponse;

import java.time.Instant;
import java.util.Set;
import com.dtached.auth.api.controller.AuthController;

/**
 * Sealed output type for {@link AuthenticationFacade#authenticate(AuthCredential)}.
 *
 * <p>Four mutually-exclusive outcomes cover every HTTP response shape the
 * auth endpoints have ever needed:
 *
 * <ul>
 *   <li>{@link Authenticated} — fully authenticated, access + refresh issued.</li>
 *   <li>{@link TwoFactorRequired} — first factor passed, second factor needed;
 *       carries a {@code pendingAuthToken} the client must echo back.</li>
 *   <li>{@link Failed} — recoverable failure (bad password, etc.); reason is
 *       a {@link AuthFailureReason} so controllers can pick status codes.</li>
 *   <li>{@link LockedOut} — lockout window active; includes retry timestamp.</li>
 * </ul>
 *
 * <p>Exhaustive {@code switch} in {@code AuthController#respond(...)} means
 * adding a new branch is a compile-time error until every caller handles it.
 */
public sealed interface AuthResult
        permits AuthResult.Authenticated,
                AuthResult.TwoFactorRequired,
                AuthResult.Failed,
                AuthResult.LockedOut {

    /**
     * Success — tokens have been persisted and are ready to return.
     *
     * <p>Carries the legacy {@link AuthResponse} for direct transport to
     * clients (the existing contract is fixed; we preserve it exactly).
     */
    record Authenticated(
            Long userId,
            String accessToken,
            String refreshToken,
            Instant accessExpiresAt,
            AuthMethod method,
            AuthResponse response
    ) implements AuthResult {
    }

    /**
     * First factor verified, second factor required. {@code pendingAuthToken}
     * is a short-lived purpose-restricted JWT that MUST NOT be accepted as an
     * access token.
     */
    record TwoFactorRequired(
            String pendingAuthToken,
            String email,
            Set<TwoFactorMethod> availableMethods,
            Instant expiresAt
    ) implements AuthResult {
    }

    /** Recoverable failure — caller picks HTTP 401/400 from the reason. */
    record Failed(AuthFailureReason reason, String userMessageKey) implements AuthResult {
    }

    /**
     * Account is in a lockout window from prior failed attempts. No further
     * validation will be attempted until {@code retryAfter}.
     */
    record LockedOut(Instant retryAfter) implements AuthResult {
    }
}
