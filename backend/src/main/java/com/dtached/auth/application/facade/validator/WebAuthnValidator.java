package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserCredential;
import com.dtached.auth.infrastructure.repository.UserCredentialRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.yubico.webauthn.AssertionRequest;
import com.yubico.webauthn.AssertionResult;
import com.yubico.webauthn.FinishAssertionOptions;
import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.data.AuthenticatorAssertionResponse;
import com.yubico.webauthn.data.ClientAssertionExtensionOutputs;
import com.yubico.webauthn.data.PublicKeyCredential;
import com.yubico.webauthn.exception.AssertionFailedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.Optional;

/**
 * Verifies {@link WebAuthnCredential} — passkey assertion check.
 *
 * <p>Hands the raw client assertion to Yubico's
 * {@link RelyingParty#finishAssertion(FinishAssertionOptions)} which performs
 * cryptographic signature verification, origin + RP-ID hash checking,
 * challenge match, user-verification flag enforcement, and sign-count
 * replay detection. On success the stored sign count is updated to the
 * authenticator's reported value.
 *
 * <p>Any failure — forged signature, wrong origin, stale sign count,
 * unknown credential, expired challenge, malformed payload — is mapped
 * to a {@link ValidationOutcome.Rejected} with the most specific
 * available reason. No fallback path accepts an unverified assertion.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebAuthnValidator implements CredentialValidator<WebAuthnCredential> {

    private final RelyingParty relyingParty;
    private final WebAuthnChallengeStore challengeStore;
    private final UserCredentialRepository credentialRepository;
    private final UserRepository userRepository;

    @Override
    public Class<WebAuthnCredential> supports() {
        return WebAuthnCredential.class;
    }

    @Override
    @Transactional
    public ValidationOutcome validate(WebAuthnCredential credential) {
        if (credential.challengeId() == null || credential.challengeId().isBlank()
                || credential.responseJson() == null || credential.responseJson().isBlank()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.MALFORMED_REQUEST);
        }

        Optional<AssertionRequest> request = challengeStore.consumeAssertionRequest(credential.challengeId());
        if (request.isEmpty()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        }

        PublicKeyCredential<AuthenticatorAssertionResponse, ClientAssertionExtensionOutputs> response;
        try {
            response = PublicKeyCredential.parseAssertionResponseJson(credential.responseJson());
        } catch (IOException e) {
            log.warn("Malformed WebAuthn assertion payload", e);
            return new ValidationOutcome.Rejected(AuthFailureReason.MALFORMED_REQUEST);
        }

        AssertionResult result;
        try {
            result = relyingParty.finishAssertion(FinishAssertionOptions.builder()
                    .request(request.get())
                    .response(response)
                    .build());
        } catch (AssertionFailedException e) {
            // Yubico throws for signature failures, wrong origin, bad RP-ID,
            // stale sign counter, etc. All map to the same failure class —
            // we log, but never leak WHICH check failed to the client.
            log.warn("WebAuthn assertion failed verification: {}", e.getMessage());
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        } catch (RuntimeException e) {
            // Defense-in-depth: any unexpected library exception must also
            // fail closed. Never fall through to "accepted".
            log.error("Unexpected error during WebAuthn assertion", e);
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        }

        if (!result.isSuccess()) {
            // finishAssertion normally throws on failure, but handle the
            // defensive case where a future library version returns
            // isSuccess=false without throwing.
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        }

        // Persist the updated sign count from the authenticator-signed
        // authenticatorData (never the client-supplied body).
        String credentialIdB64Url = result.getCredentialId().getBase64Url();
        Optional<UserCredential> stored = credentialRepository.findByCredentialId(credentialIdB64Url);
        if (stored.isEmpty()) {
            // Shouldn't happen — Yubico only reaches success if the credential
            // repository returned a row — but we guard defensively.
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        }
        UserCredential row = stored.get();
        row.setSignCount(result.getSignatureCount());
        credentialRepository.save(row);

        Optional<User> user = userRepository.findById(row.getUserId());
        if (user.isEmpty()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.UNKNOWN_PRINCIPAL);
        }
        if (!Boolean.TRUE.equals(user.get().getIsActive())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.ACCOUNT_DEACTIVATED);
        }

        return new ValidationOutcome.Verified(user.get(), AuthMethod.WEBAUTHN, false);
    }
}
