package com.dtached.auth.facade;

/**
 * WebAuthn / passkey login credential.
 *
 * <p>{@code credentialId} is the previously-registered credential handle;
 * {@code challenge} is the server-issued challenge the authenticator signed;
 * {@code signCount} is the authenticator's incrementing counter (anti-clone
 * detection). Validators pull the stored public key from the DB, verify the
 * assertion, and update {@code signCount}.
 */
public record WebAuthnCredential(
        String credentialId,
        String challenge,
        Long signCount,
        AuthContext context
) implements AuthCredential {
}
