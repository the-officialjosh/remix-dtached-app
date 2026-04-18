package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.OAuthProvider;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Abstraction over provider-specific OIDC token verification.
 *
 * <p>Keeps the network call and signature/audience checks out of
 * {@link OAuthValidator} so the validator can be unit-tested without
 * mocking {@link java.net.http.HttpClient}, and so adding a provider
 * (Apple, Facebook) is a single-file addition.
 *
 * <p>Implementations must FAIL CLOSED — returning a null/empty JsonNode,
 * throwing, or any unexpected response all count as invalid. The
 * validator treats every non-{@code verified} outcome as
 * {@link com.dtached.auth.application.facade.AuthFailureReason#INVALID_PROVIDER_TOKEN}.
 */
public interface OAuthTokenVerifier {

    /**
     * Which OAuth provider this verifier handles. Used by OAuthValidator
     * to route credentials to the correct implementation.
     */
    boolean supports(OAuthProvider provider);

    /**
     * Verify the given id token with the provider and return the decoded
     * payload (email, sub, given_name, family_name, picture, email_verified).
     *
     * @throws org.springframework.security.authentication.BadCredentialsException
     *         if the token is invalid, expired, or was not issued for this app.
     * @throws IllegalStateException
     *         if the corresponding provider is disabled or misconfigured.
     */
    JsonNode verify(OAuthProvider provider, String idToken);
}
