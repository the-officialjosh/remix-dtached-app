package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.auth.application.service.EncryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TotpValidatorTest {

    @Mock private JwtDecoder pendingAuthJwtDecoder;
    @Mock private UserRepository userRepository;
    @Mock private EncryptionService encryptionService;
    @Mock private TotpCodeVerifier totpCodeVerifier;

    private TotpValidator validator;
    private User user;

    @BeforeEach
    void setUp() {
        validator = new TotpValidator(
                pendingAuthJwtDecoder, userRepository, encryptionService, totpCodeVerifier);

        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .isActive(true)
                .twoFactorEnabled(true)
                .totpSecret("encrypted-secret")
                .totpFailureCount(0)
                .build();
    }

    @Test
    void supports_returnsTotpStepUpCredentialClass() {
        assertEquals(TotpStepUpCredential.class, validator.supports());
    }

    @Test
    void validate_returnsMalformed_whenTokenBlank() {
        var outcome = validator.validate(new TotpStepUpCredential("", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
        verifyNoInteractions(pendingAuthJwtDecoder, userRepository, totpCodeVerifier);
    }

    @Test
    void validate_returnsMalformed_whenCodeWrongLength() {
        var outcome = validator.validate(new TotpStepUpCredential("tok", "12345", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
    }

    /**
     * CRITICAL SECURITY TEST — an access token replayed into the 2FA endpoint
     * must be rejected. The {@code pendingAuthJwtDecoder} bean is wired with
     * {@link com.dtached.auth.infrastructure.jwt.PendingAuthPurposeValidator}, which
     * throws {@link BadJwtException} for any non-pending-auth token.
     */
    @Test
    @DisplayName("Access token with purpose=access is rejected at decode — 2FA bypass prevented")
    void validate_rejectsAccessTokenAsPendingAuthToken() {
        when(pendingAuthJwtDecoder.decode("access-token"))
                .thenThrow(new BadJwtException("JWT purpose claim 'access' is not a pending-auth token"));

        var outcome = validator.validate(
                new TotpStepUpCredential("access-token", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN, rejected.reason());
        verifyNoInteractions(userRepository, totpCodeVerifier);
    }

    @Test
    void validate_rejectsExpiredPendingAuthToken() {
        when(pendingAuthJwtDecoder.decode("tok"))
                .thenThrow(new BadJwtException("expired"));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN, rejected.reason());
    }

    @Test
    void validate_returnsUnknownPrincipal_whenUserNotFound() {
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("missing@test.com"));
        when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.UNKNOWN_PRINCIPAL, rejected.reason());
    }

    @Test
    void validate_returnsDeactivated_whenUserInactive() {
        user.setIsActive(false);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_DEACTIVATED, rejected.reason());
    }

    @Test
    void validate_returnsInvalidPendingAuthToken_when2faDisabled() {
        user.setTwoFactorEnabled(false);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN, rejected.reason());
    }

    @Test
    void validate_returnsInvalidTotpCode_whenCodeWrong() {
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "000000")).thenReturn(false);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "000000", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_TOTP_CODE, rejected.reason());
    }

    @Test
    void validate_returnsInvalidTotpCode_whenDecryptionFails() {
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt(any())).thenThrow(new RuntimeException("decrypt failed"));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_TOTP_CODE, rejected.reason());
    }

    @Test
    void validate_returnsVerified_forCorrectPendingAuthAndCode() {
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "123456")).thenReturn(true);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.TOTP, verified.method());
        assertEquals(user, verified.user());
        assertFalse(verified.requiresSecondFactor());
    }

    // ─────────────────────── #357 — TOTP failure counter ───────────────────────

    /**
     * #357 — bad TOTP code atomically increments the per-user failure counter
     * and mirrors the increment in memory so the current request sees the new value.
     */
    @Test
    @DisplayName("#357 — bad TOTP code calls atomic increment and mirrors value in memory")
    void validate_incrementsFailureCounter_onBadCode() {
        user.setTotpFailureCount(1);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "000000")).thenReturn(false);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "000000", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_TOTP_CODE, rejected.reason());
        // In-memory mirror: validator bumps the local object by +1 for this request's
        // downstream logic; the authoritative increment happened at the DB level.
        assertEquals(2, user.getTotpFailureCount());
        verify(userRepository).incrementTotpFailureCount(user.getId());
        verify(userRepository, never()).save(any());
    }

    /**
     * #357 — five rejected codes total trip the threshold and return
     * TOTP_LOCKED_OUT on the 5th attempt.
     */
    @Test
    @DisplayName("#357 — 5th consecutive bad code crosses threshold and returns TOTP_LOCKED_OUT")
    void validate_returnsTotpLockedOut_atThreshold() {
        user.setTotpFailureCount(4);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "000000")).thenReturn(false);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "000000", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.TOTP_LOCKED_OUT, rejected.reason());
        assertEquals(5, user.getTotpFailureCount());
        verify(userRepository).incrementTotpFailureCount(user.getId());
    }

    /**
     * #357 — subsequent requests with an already-locked-out counter are
     * rejected without even trying the code. The counter does NOT increment
     * further (it was already incremented at threshold on the offending attempt).
     */
    @Test
    @DisplayName("#357 — already at threshold short-circuits before verifying the code")
    void validate_shortCircuitsWhenAlreadyAtThreshold() {
        user.setTotpFailureCount(5);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.TOTP_LOCKED_OUT, rejected.reason());
        // short-circuit: no decrypt, no verify, no DB writes
        verifyNoInteractions(encryptionService, totpCodeVerifier);
        verify(userRepository, never()).incrementTotpFailureCount(any());
        verify(userRepository, never()).resetTotpFailureCount(any());
        verify(userRepository, never()).save(any());
    }

    /**
     * #357 — successful TOTP after previous failures atomically resets the counter.
     */
    @Test
    @DisplayName("#357 — successful TOTP calls atomic reset and zeroes in-memory value")
    void validate_resetsFailureCounter_onSuccess() {
        user.setTotpFailureCount(3);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "123456")).thenReturn(true);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(0, user.getTotpFailureCount());
        verify(userRepository).resetTotpFailureCount(user.getId());
        verify(userRepository, never()).save(any());
    }

    /**
     * #357 — successful TOTP with no prior failures does NOT call the reset
     * query (the counter is already 0 — skipping the DB write is the
     * optimisation preserved from the original design).
     */
    @Test
    @DisplayName("#357 — successful TOTP with zero counter does not call reset or save")
    void validate_doesNotReset_onSuccessWhenCounterAlreadyZero() {
        user.setTotpFailureCount(0);
        when(pendingAuthJwtDecoder.decode("tok")).thenReturn(jwtWithSubject("p@test.com"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "123456")).thenReturn(true);

        validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        verify(userRepository, never()).resetTotpFailureCount(any());
        verify(userRepository, never()).save(any());
    }

    private static Jwt jwtWithSubject(String subject) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", subject);
        claims.put("purpose", "pending_auth");
        return new Jwt("token-value",
                Instant.now(),
                Instant.now().plusSeconds(300),
                Map.of("alg", "HS256"),
                claims);
    }
}
