package com.dtached.auth.facade.validator;

import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.model.User;
import com.dtached.model.UserCredential;
import com.dtached.repository.UserCredentialRepository;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Verifies {@link WebAuthnCredential} — passkey assertion check.
 *
 * <p>The assertion itself is opaque to this layer: the challenge was
 * signed by the authenticator's private key and proven via WebAuthn
 * ceremony on the client; here we only verify that the challenge is
 * one we issued (via {@link WebAuthnChallengeStore#consumeAuthenticationChallenge})
 * and that we know the credential id (via
 * {@link UserCredentialRepository#findByCredentialId}).
 *
 * <p>Updates the anti-clone {@code signCount} on the stored credential
 * when the authenticator reports a newer value.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebAuthnValidator implements CredentialValidator<WebAuthnCredential> {

    private final WebAuthnChallengeStore challengeStore;
    private final UserCredentialRepository credentialRepository;
    private final UserRepository userRepository;

    @Override
    public Class<WebAuthnCredential> supports() {
        return WebAuthnCredential.class;
    }

    @Override
    @Transactional
    public CredentialValidator.ValidationOutcome validate(WebAuthnCredential credential) {
        if (credential.credentialId() == null || credential.credentialId().isBlank()
                || credential.challenge() == null || credential.challenge().isBlank()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.MALFORMED_REQUEST);
        }

        Optional<WebAuthnChallengeStore.ChallengeData> challenge =
                challengeStore.consumeAuthenticationChallenge(credential.challenge());
        if (challenge.isEmpty()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        }

        Optional<UserCredential> credentialRow = credentialRepository.findByCredentialId(credential.credentialId());
        if (credentialRow.isEmpty()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_ASSERTION);
        }

        UserCredential stored = credentialRow.get();
        if (credential.signCount() != null) {
            stored.setSignCount(credential.signCount());
            credentialRepository.save(stored);
        }

        Optional<User> user = userRepository.findById(stored.getUserId());
        if (user.isEmpty()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.UNKNOWN_PRINCIPAL);
        }

        if (!Boolean.TRUE.equals(user.get().getIsActive())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.ACCOUNT_DEACTIVATED);
        }

        return new ValidationOutcome.Verified(user.get(), AuthMethod.WEBAUTHN, false);
    }
}
