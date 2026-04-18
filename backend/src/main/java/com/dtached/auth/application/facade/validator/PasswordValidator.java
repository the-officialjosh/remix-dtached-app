package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * Verifies {@link PasswordCredential} — bcrypt compare + 2FA detection + a
 * read-only lockout gate.
 *
 * <p>Does NOT mutate lockout counters, refresh tokens, or issue JWTs.
 * The facade owns those concerns. This validator is INTENTIONALLY narrow
 * so a SAML/magic-link/future strategy can adopt the same shape.
 *
 * <p>Returns {@link ValidationOutcome.Verified} with
 * {@code requiresSecondFactor=true} when the user has 2FA enabled — the
 * facade translates that into a {@link com.dtached.auth.application.facade.AuthResult.TwoFactorRequired}
 * response rather than issuing an access token.
 *
 * <p><b>Lockout gate (#384):</b> at steady-state this path is only reached
 * after {@code PasswordAuthenticationProvider.checkLockout()} has already
 * thrown {@code LockedException}, so the gate here is defence-in-depth —
 * guards against the validator being invoked through any future direct
 * path (legacy rollback, batch job, test harness) without the provider's
 * pre-check. Returns {@code INVALID_CREDENTIALS} rather than a dedicated
 * {@code ACCOUNT_LOCKED} reason because (a) no UX divergence surfaces today
 * (the provider path is the only live caller, and it emits
 * {@link com.dtached.auth.application.facade.AuthResult.LockedOut} via
 * {@code LockedException} before reaching here) and (b) the reason set
 * exposed to clients deliberately stays minimal.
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
