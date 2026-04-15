package com.dtached.auth.facade.validator;

import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.PasswordCredential;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * Verifies {@link PasswordCredential} — bcrypt compare + 2FA detection.
 *
 * <p>Does NOT mutate lockout counters, refresh tokens, or issue JWTs.
 * The facade owns those concerns. This validator is INTENTIONALLY narrow
 * so a SAML/magic-link/future strategy can adopt the same shape.
 *
 * <p>Returns {@link ValidationOutcome.Verified} with
 * {@code requiresSecondFactor=true} when the user has 2FA enabled — the
 * facade translates that into a {@link com.dtached.auth.facade.AuthResult.TwoFactorRequired}
 * response rather than issuing an access token.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordValidator implements CredentialValidator<PasswordCredential> {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public Class<PasswordCredential> supports() {
        return PasswordCredential.class;
    }

    @Override
    public CredentialValidator.ValidationOutcome validate(PasswordCredential credential) {
        if (credential.email() == null || credential.email().isBlank()
                || credential.password() == null) {
            return new ValidationOutcome.Rejected(AuthFailureReason.MALFORMED_REQUEST);
        }

        String normalisedEmail = credential.email().toLowerCase(Locale.ROOT).trim();
        Optional<User> found = userRepository.findByEmail(normalisedEmail);
        if (found.isEmpty()) {
            // Same reason as wrong-password to avoid user enumeration.
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS);
        }

        User user = found.get();

        // Rollback-path lockout gate (#384). Spring Security's PasswordAuthenticationProvider
        // pre-checks lockout and throws LockedException before delegating; when the facade
        // feature flag is off, this validator is the only gate the request passes through.
        // Same reason as wrong-password to preserve the anti-enumeration contract.
        LocalDateTime lockedUntil = user.getLockedUntil();
        if (lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS);
        }

        if (!passwordEncoder.matches(credential.password(), user.getPasswordHash())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS);
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            return new ValidationOutcome.Rejected(AuthFailureReason.ACCOUNT_DEACTIVATED);
        }

        boolean requires2fa = Boolean.TRUE.equals(user.getTwoFactorEnabled());
        return new ValidationOutcome.Verified(user, AuthMethod.PASSWORD, requires2fa);
    }
}
