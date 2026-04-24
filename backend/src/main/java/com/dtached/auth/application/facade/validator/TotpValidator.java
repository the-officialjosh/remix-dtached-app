package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.auth.application.service.EncryptionService;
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
 * {@link com.dtached.auth.infrastructure.jwt.PendingAuthPurposeValidator} so it
 * rejects access tokens on decode — blocking the "replay access token
 * to bypass 2FA" attack at the decoder layer.
 *
 * <p>The user's TOTP secret is stored encrypted on the {@code User}
 * row; we decrypt via {@link EncryptionService} before passing to the
 * {@link TotpCodeVerifier}.
 *
 * <p>Per-user TOTP failure counter (#357): the per-IP RateLimitFilter alone
 * cannot stop a distributed brute-force attempt within the 5-minute
 * pending-auth window. This validator therefore maintains a counter on the
 * {@code User} row that increments on every rejected 6-digit code, resets
 * on success, and returns {@link AuthFailureReason#TOTP_LOCKED_OUT} once the
 * count reaches {@value #MAX_TOTP_FAILURES} — forcing the user to log in
 * again from scratch (password + TOTP). The facade will not issue access
 * tokens on that outcome; the UI redirects back to login.
 */
@Component
@Slf4j
public class TotpValidator implements CredentialValidator<TotpStepUpCredential> {

    /**
     * Distributed-brute-force threshold (#357). Five distinct bad codes
     * across any number of IPs within the 5-minute pending-auth window
     * force full re-login. With ±1-step tolerance a 6-digit code has
     * roughly 3-in-10^6 acceptance probability, so five guesses is still
     * ~1.5-in-10^6 — comfortably below any usability threshold the legit
     * user would notice, but hard for an attacker to work around.
     */
    static final int MAX_TOTP_FAILURES = 5;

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

        // #357 — if the counter is already at-or-above the threshold (e.g. a
        // previous bad attempt tripped it and the client retried with the same
        // pending-auth token), short-circuit before even trying the code. The
        // only way out is a fresh full login — which resets the counter via
        // the onFullLoginSuccess hook wired into the facade.
        if (getFailureCount(user) >= MAX_TOTP_FAILURES) {
            log.warn("TOTP locked-out for user #{} — {} prior failures", user.getId(), getFailureCount(user));
            return new ValidationOutcome.Rejected(AuthFailureReason.TOTP_LOCKED_OUT);
        }

        String decryptedSecret;
        try {
            decryptedSecret = encryptionService.decrypt(user.getTotpSecret());
        } catch (Exception e) {
            log.error("Failed to decrypt TOTP secret for user {}", user.getId(), e);
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_TOTP_CODE);
        }

        if (!totpCodeVerifier.isValid(decryptedSecret, credential.code())) {
            // Atomic DB increment — prevents lost updates under concurrent bad attempts.
            userRepository.incrementTotpFailureCount(user.getId());
            // Mirror the authoritative DB state in memory so the threshold check below
            // and any downstream logging see the updated value for this request.
            int next = getFailureCount(user) + 1;
            user.setTotpFailureCount(next);
            if (next >= MAX_TOTP_FAILURES) {
                log.warn("TOTP locked-out for user #{} — reached threshold ({} failures)",
                        user.getId(), next);
                return new ValidationOutcome.Rejected(AuthFailureReason.TOTP_LOCKED_OUT);
            }
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_TOTP_CODE);
        }

        // Successful TOTP — atomically reset the counter so the next flow starts clean.
        if (getFailureCount(user) > 0) {
            userRepository.resetTotpFailureCount(user.getId());
            user.setTotpFailureCount(0);
        }

        return new ValidationOutcome.Verified(user, AuthMethod.TOTP, false);
    }

    private static int getFailureCount(User user) {
        Integer v = user.getTotpFailureCount();
        return v == null ? 0 : v;
    }
}
