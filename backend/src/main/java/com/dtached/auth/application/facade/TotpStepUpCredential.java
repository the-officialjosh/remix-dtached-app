package com.dtached.auth.application.facade;

/**
 * Second factor (TOTP) step-up credential.
 *
 * <p>Presented after a password login returned
 * {@link AuthResult.TwoFactorRequired}. The {@code pendingAuthToken} is a
 * short-lived JWT with a strict {@code purpose=pending_auth} claim. Two
 * enforcement directions, both locked in by {@code JwtPurposeClaimBoundaryTest}:
 * <ul>
 *   <li>A {@code pending_auth} token MUST NOT be accepted anywhere an access
 *       token would be (Bearer auth, JWT filter).</li>
 *   <li>An access token MUST NOT be accepted at the 2FA step-up endpoint —
 *       the {@code pendingAuthJwtDecoder} bean rejects any JWT whose
 *       {@code purpose} claim isn't {@code pending_auth}.</li>
 * </ul>
 */
public record TotpStepUpCredential(String pendingAuthToken, String code, AuthContext context)
        implements AuthCredential {
}
