package com.dtached.auth.application.facade;

import com.dtached.auth.domain.entity.User;

/**
 * Public entry point for all authentication flows.
 *
 * <p>Four login paths (password, OAuth, WebAuthn, TOTP step-up) plus
 * refresh and logout converge on this single facade. Controllers carry
 * no auth logic — they collect an {@link AuthContext} from the request,
 * build the right {@link AuthCredential}, and delegate.
 *
 * <p>Implementations own the cross-cutting pipeline:
 * <ul>
 *   <li>lockout check <b>before</b> expensive validation</li>
 *   <li>dispatch to the right {@link CredentialValidator}</li>
 *   <li>lockout engagement after failed attempts</li>
 *   <li>step-up conversion for 2FA-enabled users</li>
 *   <li>JWT + refresh token issuance with rotation</li>
 *   <li>login session recording + new-device alerts</li>
 *   <li>audit logging</li>
 * </ul>
 *
 * <p>Extending to a 5th mode means adding a permitted record to
 * {@link AuthCredential} plus a matching {@code @Component}
 * {@link CredentialValidator} — no facade edits.
 */
public interface AuthenticationFacade {

    /**
     * Authenticate the supplied credential. Returns one of four sealed
     * {@link AuthResult} shapes — never throws for recoverable failures.
     */
    AuthResult authenticate(AuthCredential credential);

    /**
     * Exchange a refresh token for a new access token pair. Rotates the
     * refresh token.
     *
     * <p>Returns {@link AuthResult.Failed} with
     * {@link AuthFailureReason#INVALID_CREDENTIALS} when the refresh
     * token is missing, expired, or revoked — lets controllers map to
     * the right HTTP status without throwing.
     */
    AuthResult refresh(String refreshToken, AuthContext context);

    /**
     * Revoke the supplied refresh token. Silent no-op if the token is
     * blank so clients can call this idempotently.
     */
    void logout(String refreshToken, AuthContext context);

    /**
     * Link an OAuth provider account to {@code currentUser} by verifying the
     * supplied provider token and persisting the provider subject on the user record.
     *
     * <p>Behaviour matrix:
     * <ul>
     *   <li>Token invalid / unverifiable → {@link AuthFailureReason#INVALID_PROVIDER_TOKEN}.</li>
     *   <li>Token's email does not match {@code currentUser.getEmail()} (case-insensitive) →
     *       {@link AuthFailureReason#OAUTH_LINK_EMAIL_MISMATCH}.</li>
     *   <li>Token's {@code sub} is already bound to a <em>different</em> Dtached user →
     *       {@link AuthFailureReason#OAUTH_LINK_SUBJECT_CONFLICT}.</li>
     *   <li>Token's {@code sub} is already bound to {@code currentUser} (same subject) →
     *       idempotent success. No write occurs; the existing link is preserved.</li>
     *   <li>Happy path: writes the provider + subject, logs an audit row. →
     *       {@link AuthResult.Authenticated} with a fresh access + refresh token pair.</li>
     * </ul>
     *
     * @param currentUser the already-authenticated user requesting the link
     * @param idToken     raw provider token (OIDC ID token for Google; authorization code for Apple)
     * @param provider    which OAuth provider to link; defaults to {@code GOOGLE} for backward compat
     * @param firstName   optional first name from Apple's one-time name payload (may be null)
     * @param lastName    optional last name from Apple's one-time name payload (may be null)
     * @return {@link AuthResult.Authenticated} on success,
     *         {@link AuthResult.Failed} on any rejection
     */
    AuthResult linkOAuth(User currentUser, String idToken, OAuthProvider provider,
                         String firstName, String lastName);
}
