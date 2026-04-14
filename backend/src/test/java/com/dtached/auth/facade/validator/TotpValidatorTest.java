package com.dtached.auth.facade.validator;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import com.dtached.security.JwtService;
import com.dtached.service.EncryptionService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TotpValidatorTest {

    @Mock private JwtService jwtService;
    @Mock private UserRepository userRepository;
    @Mock private EncryptionService encryptionService;
    @Mock private TotpCodeVerifier totpCodeVerifier;
    @InjectMocks private TotpValidator validator;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .isActive(true)
                .twoFactorEnabled(true)
                .totpSecret("encrypted-secret")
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
        verifyNoInteractions(jwtService, userRepository, totpCodeVerifier);
    }

    @Test
    void validate_returnsMalformed_whenCodeWrongLength() {
        var outcome = validator.validate(new TotpStepUpCredential("tok", "12345", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
    }

    /**
     * CRITICAL SECURITY TEST — a regular access token replayed into the
     * 2FA endpoint must be rejected because JwtService throws on mismatched
     * purpose claim.
     */
    @Test
    void validate_rejectsAccessTokenAsPendingAuthToken() {
        when(jwtService.validatePendingAuthTokenAndExtractEmail("access-token"))
                .thenThrow(new JwtException("Token is not a pending-auth token (purpose=access)"));

        var outcome = validator.validate(
                new TotpStepUpCredential("access-token", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN, rejected.reason());
        verifyNoInteractions(userRepository, totpCodeVerifier);
    }

    @Test
    void validate_rejectsExpiredPendingAuthToken() {
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok"))
                .thenThrow(new JwtException("expired"));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN, rejected.reason());
    }

    @Test
    void validate_returnsUnknownPrincipal_whenUserNotFound() {
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok")).thenReturn("missing@test.com");
        when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.UNKNOWN_PRINCIPAL, rejected.reason());
    }

    @Test
    void validate_returnsDeactivated_whenUserInactive() {
        user.setIsActive(false);
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok")).thenReturn("p@test.com");
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_DEACTIVATED, rejected.reason());
    }

    @Test
    void validate_returnsInvalidPendingAuthToken_when2faDisabled() {
        user.setTwoFactorEnabled(false);
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok")).thenReturn("p@test.com");
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN, rejected.reason());
    }

    @Test
    void validate_returnsInvalidTotpCode_whenCodeWrong() {
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok")).thenReturn("p@test.com");
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "000000")).thenReturn(false);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "000000", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_TOTP_CODE, rejected.reason());
    }

    @Test
    void validate_returnsInvalidTotpCode_whenDecryptionFails() {
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok")).thenReturn("p@test.com");
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt(any())).thenThrow(new RuntimeException("decrypt failed"));

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_TOTP_CODE, rejected.reason());
    }

    @Test
    void validate_returnsVerified_forCorrectPendingAuthAndCode() {
        when(jwtService.validatePendingAuthTokenAndExtractEmail("tok")).thenReturn("p@test.com");
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("encrypted-secret")).thenReturn("plaintext-secret");
        when(totpCodeVerifier.isValid("plaintext-secret", "123456")).thenReturn(true);

        var outcome = validator.validate(new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.TOTP, verified.method());
        assertEquals(user, verified.user());
        assertFalse(verified.requiresSecondFactor());
    }
}
