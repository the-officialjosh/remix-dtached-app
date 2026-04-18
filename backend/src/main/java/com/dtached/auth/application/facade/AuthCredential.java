package com.dtached.auth.application.facade;

/**
 * Sealed input type for {@link AuthenticationFacade#authenticate(AuthCredential)}.
 *
 * <p>Each permitted record captures exactly the inputs a single verification
 * strategy needs; the facade dispatches on the runtime type of the credential
 * to the matching {@link CredentialValidator} bean. Adding a 5th auth mode
 * (e.g. SAML, magic-link) means adding a new permits entry plus a matching
 * {@code @Component} — no facade edits.
 *
 * <p>Every credential carries an {@link AuthContext} so downstream concerns
 * (audit, login-session tracking, new-device alerts) see the same data
 * regardless of which branch authenticated.
 */
public sealed interface AuthCredential
        permits PasswordCredential, OAuthCredential, WebAuthnCredential, TotpStepUpCredential {
    AuthContext context();
}
