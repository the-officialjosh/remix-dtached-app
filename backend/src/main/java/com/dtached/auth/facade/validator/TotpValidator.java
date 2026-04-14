package com.dtached.auth.facade.validator;

import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import com.dtached.security.JwtService;
import com.dtached.service.EncryptionService;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

/**
 * Verifies {@link TotpStepUpCredential} — pending-auth token + TOTP code.
 *
 * <p>CRITICAL security boundary: the {@code pendingAuthToken} must carry
 * the {@code purpose=pending_auth} claim. {@link JwtService#validatePendingAuthTokenAndExtractEmail(String)}
 * throws if an access token or any other JWT is submitted instead,
 * blocking the "replay access token to bypass 2FA" attack.
 *
 * <p>The user's TOTP secret is stored encrypted on the {@code User}
 * row; we decrypt via {@link EncryptionService} before passing to the
 * {@link TotpCodeVerifier}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TotpValidator implements CredentialValidator<TotpStepUpCredential> {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final EncryptionService encryptionService;
    private final TotpCodeVerifier totpCodeVerifier;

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
            email = jwtService.validatePendingAuthTokenAndExtractEmail(credential.pendingAuthToken());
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
