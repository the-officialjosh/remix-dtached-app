package com.dtached.auth.facade.validator;

import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import com.dtached.service.EncryptionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

/**
 * Verifies {@link TotpStepUpCredential} — pending-auth token + TOTP code.
 *
 * <p>CRITICAL security boundary: the {@code pendingAuthToken} must carry
 * the {@code purpose=pending_auth} claim. The injected
 * {@code pendingAuthJwtDecoder} bean is wired with a
 * {@link com.dtached.auth.spring.jwt.PendingAuthPurposeValidator} so it
 * rejects access tokens on decode — blocking the "replay access token
 * to bypass 2FA" attack at the decoder layer.
 *
 * <p>The user's TOTP secret is stored encrypted on the {@code User}
 * row; we decrypt via {@link EncryptionService} before passing to the
 * {@link TotpCodeVerifier}.
 */
@Component
@Slf4j
public class TotpValidator implements CredentialValidator<TotpStepUpCredential> {

    private final JwtDecoder pendingAuthJwtDecoder;
    private final UserRepository userRepository;
    private final EncryptionService encryptionService;
    private final TotpCodeVerifier totpCodeVerifier;

    public TotpValidator(
            @Qualifier("pendingAuthJwtDecoder") JwtDecoder pendingAuthJwtDecoder,
            UserRepository userRepository,
            EncryptionService encryptionService,
            TotpCodeVerifier totpCodeVerifier
    ) {
        this.pendingAuthJwtDecoder = pendingAuthJwtDecoder;
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.totpCodeVerifier = totpCodeVerifier;
    }

    @Override
    public Class<TotpStepUpCredential> supports() {
        return TotpStepUpCredential.class;
    }

    @Override
    public CredentialValidator.ValidationOutcome validate(TotpStepUpCredential credential) {
        if (credential.pendingAuthToken() == null || credential.pendingAuthToken().isBlank()
                || credential.code() == null || credential.code().length() != 6) {
            return new ValidationOutcome.Rejected(AuthFailureReason.MALFORMED_REQUEST);
        }

        String email;
        try {
            Jwt jwt = pendingAuthJwtDecoder.decode(credential.pendingAuthToken());
            email = jwt.getSubject();
        } catch (JwtException e) {
            log.warn("Rejected pending-auth token: {}", e.getMessage());
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN);
        }

        if (email == null || email.isBlank()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN);
        }

        Optional<User> found = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim());
        if (found.isEmpty()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.UNKNOWN_PRINCIPAL);
        }
        User user = found.get();

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.ACCOUNT_DEACTIVATED);
        }

        if (!Boolean.TRUE.equals(user.getTwoFactorEnabled()) || user.getTotpSecret() == null) {
            // 2FA not enabled for this user — pending token is meaningless
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN);
        }

        String decryptedSecret;
        try {
            decryptedSecret = encryptionService.decrypt(user.getTotpSecret());
        } catch (Exception e) {
            log.error("Failed to decrypt TOTP secret for user {}", user.getId(), e);
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_TOTP_CODE);
        }

        if (!totpCodeVerifier.isValid(decryptedSecret, credential.code())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_TOTP_CODE);
        }

        return new ValidationOutcome.Verified(user, AuthMethod.TOTP, false);
    }
}
