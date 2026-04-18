package com.dtached.auth.application.facade;

/**
 * Third-party OIDC login credential.
 *
 * <p>For Apple, {@code idToken} is actually an authorization code — see
 * {@code AppleOAuthTokenVerifier}. {@code firstName} / {@code lastName} come
 * from Apple's one-time name payload delivered by the frontend on the very
 * first sign-in; they are {@code null} for Google and for repeat Apple
 * sign-ins (Apple only sends names once).
 *
 * <p>For Google, {@code idToken} is a standard OIDC JWT whose signature,
 * audience, and email-verified claims are validated by
 * {@code GoogleOAuthTokenVerifier}. {@code firstName} and {@code lastName}
 * are always {@code null} — Google names are extracted from the JWT payload
 * by the verifier itself.
 */
public record OAuthCredential(
        OAuthProvider provider,
        String idToken,
        String firstName,  // Apple one-time name (null for Google / repeat Apple sign-in)
        String lastName,
        AuthContext context
) implements AuthCredential {
}
