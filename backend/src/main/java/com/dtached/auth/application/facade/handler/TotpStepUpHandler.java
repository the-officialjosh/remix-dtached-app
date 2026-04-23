package com.dtached.auth.application.facade.handler;

import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Handles the TOTP step-up credential path. Extracted from
 * {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>TOTP is the only credential mode that cannot present an email hint
 * (the flow is keyed by the pending-auth token from the first factor),
 * so {@code emailHintForLockout} is always {@code null} — {@code AUTH_FAILED}
 * rows will have a null {@code entityId} unless a downstream provider
 * populates one via {@code AccountLinkRequiredException#getTargetEmail()}
 * (which TOTP never does).
 */
@Service
@RequiredArgsConstructor
public class TotpStepUpHandler {

    private final AuthPipeline authPipeline;

    public AuthResult authenticate(TotpStepUpCredential credential) {
        return authPipeline.authenticateViaManager(
                TotpAuthenticationToken.unauthenticated(
                        credential.pendingAuthToken(), credential.code(), credential.context()),
                null);
    }
}
