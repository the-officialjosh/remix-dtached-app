package com.dtached.auth.facade;

/**
 * Second factor (TOTP) step-up credential.
 *
 * <p>Presented after a password login returned
 * {@link AuthResult.TwoFactorRequired}. The {@code pendingAuthToken} is a
 * short-lived JWT with a strict {@code purpose=2fa} claim — it must not be
 * accepted anywhere an access token would be.
 */
public record TotpStepUpCredential(String pendingAuthToken, String code, AuthContext context)
        implements AuthCredential {
}
