package com.dtached.auth.application.facade.handler;

import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Handles the password credential path. Extracted from
 * {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>Responsible for:
 * <ul>
 *   <li>building the {@link PasswordAuthenticationToken} from the credential,
 *       carrying the email/password/context as Spring Security expects</li>
 *   <li>supplying the caller-provided email as the
 *       {@code emailHintForLockout} so {@code AUTH_FAILED} audit rows can
 *       resolve the user id even when the pre-auth lockout rejects before
 *       the {@code User} principal is loaded</li>
 *   <li>routing to {@link AuthPipeline} for the cross-credential pipeline
 *       (exception mapping, principal validation, 2FA step-up, success
 *       audit + JWT minting)</li>
 * </ul>
 *
 * <p>This is a very thin module by design — the password-specific surface
 * really is just the credential-to-token mapping. Keeping it behind a
 * {@code @Service} boundary lets each credential mode evolve independently
 * (e.g. swap hashing strategy or carry a new context field) without
 * touching the facade.
 */
@Service
@RequiredArgsConstructor
public class PasswordAuthHandler {

    private final AuthPipeline authPipeline;

    public AuthResult authenticate(PasswordCredential credential) {
        return authPipeline.authenticateViaManager(
                PasswordAuthenticationToken.unauthenticated(
                        credential.email(), credential.password(), credential.context()),
                credential.email());
    }
}
