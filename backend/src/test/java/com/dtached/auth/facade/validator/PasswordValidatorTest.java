package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordValidatorTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private PasswordValidator validator;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .passwordHash("hash")
                .role(UserRole.PLAYER)
                .isActive(true)
                .build();
    }

    @Test
    void supports_returnsPasswordCredentialClass() {
        assertEquals(PasswordCredential.class, validator.supports());
    }

    @Test
    void validate_returnsVerified_forCorrectPassword() {
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        var outcome = validator.validate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        var verified = (CredentialValidator.ValidationOutcome.Verified) outcome;
        assertEquals(AuthMethod.PASSWORD, verified.method());
        assertEquals(user, verified.user());
        assertFalse(verified.requiresSecondFactor());
    }

    @Test
    void validate_returnsRejectedInvalidCredentials_forWrongPassword() {
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("bad", "hash")).thenReturn(false);

        var outcome = validator.validate(new PasswordCredential("p@test.com", "bad", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, rejected.reason());
    }

    @Test
    void validate_returnsRejectedInvalidCredentials_forUnknownEmail_noEnumeration() {
        when(userRepository.findByEmail("x@test.com")).thenReturn(Optional.empty());

        var outcome = validator.validate(new PasswordCredential("x@test.com", "pw", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        // Important: same reason as wrong-password to prevent enumeration.
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, rejected.reason());
    }

    @Test
    void validate_returnsRejectedDeactivated_whenAccountInactive() {
        user.setIsActive(false);
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        var outcome = validator.validate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_DEACTIVATED, rejected.reason());
    }

    @Test
    void validate_returnsVerifiedRequiresSecondFactor_when2faEnabled() {
        user.setTwoFactorEnabled(true);
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        var outcome = validator.validate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertTrue(verified.requiresSecondFactor());
    }

    @Test
    void validate_normalisesEmailToLowercaseAndTrims() {
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        var outcome = validator.validate(new PasswordCredential("  P@Test.COM  ", "pw", AuthContext.empty()));

        assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        verify(userRepository).findByEmail("p@test.com");
    }

    @Test
    void validate_returnsMalformed_whenEmailBlank() {
        var outcome = validator.validate(new PasswordCredential("", "pw", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
        verifyNoInteractions(userRepository);
    }

    @Test
    void validate_returnsMalformed_whenPasswordNull() {
        var outcome = validator.validate(new PasswordCredential("p@test.com", null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
        verifyNoInteractions(userRepository);
    }

    /**
     * Legacy rollback path (#384): when the Spring Security feature flag is off,
     * password auth flows through this validator directly instead of
     * {@code PasswordAuthenticationProvider}. In that path, we must still honour
     * the lockout window so a locked account can't be brute-forced during an
     * emergency rollback. Rejection uses {@code INVALID_CREDENTIALS} to match
     * the anti-enumeration contract everywhere else in this class.
     */
    @Test
    void validate_returnsRejectedInvalidCredentials_whenAccountLocked() {
        user.setLockedUntil(LocalDateTime.now().plusMinutes(5));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        var outcome = validator.validate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, rejected.reason());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void validate_proceedsNormally_whenLockoutExpired() {
        user.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hash")).thenReturn(true);

        var outcome = validator.validate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
    }
}
