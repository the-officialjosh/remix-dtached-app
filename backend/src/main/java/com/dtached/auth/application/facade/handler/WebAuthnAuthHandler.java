package com.dtached.auth.application.facade.handler;

import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Handles the WebAuthn credential path. Extracted from
 * {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>WebAuthn is passwordless — the server-issued challenge is redeemed
 * by the client-side authenticator response JSON. There is no email in
 * the credential itself (the challenge already binds to a user id), so
 * {@code emailHintForLockout} is {@code null}. The concrete
 * {@code WebAuthnAuthenticationProvider} validates the assertion against
 * the stored credential.
 */
@Service
@RequiredArgsConstructor
public class WebAuthnAuthHandler {

    private final AuthPipeline authPipeline;

    public AuthResult authenticate(WebAuthnCredential credential) {
        return authPipeline.authenticateViaManager(
                WebAuthnAuthenticationToken.unauthenticated(
                        credential.challengeId(), credential.responseJson(), credential.context()),
                null);
    }
}
