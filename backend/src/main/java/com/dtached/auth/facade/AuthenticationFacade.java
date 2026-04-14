package com.dtached.auth.facade;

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
}
