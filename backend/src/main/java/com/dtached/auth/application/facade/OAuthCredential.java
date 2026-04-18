package com.dtached.auth.application.facade;

/**
 * Third-party OIDC login credential (currently Google only).
 *
 * <p>{@code idToken} is the JWT issued by the provider — its signature,
 * audience, and email-verified claims are validated by the corresponding
 * {@link CredentialValidator}.
 */
public record OAuthCredential(OAuthProvider provider, String idToken, AuthContext context)
        implements AuthCredential {
}
