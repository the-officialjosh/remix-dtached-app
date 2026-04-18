package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.validator.PasswordValidator;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link PasswordAuthenticationProvider} — the Spring-Security
 * bridge wrapping the RFC D {@link PasswordValidator}.
 *
 * <p>Three behavioural contracts under test:
 * <ol>
 *   <li>Pre-check: if {@code User.lockedUntil &gt; now}, throw
 *       {@link LockedException} WITHOUT invoking the validator (no bcrypt work
 *       on a locked account).</li>
 *   <li>Validator outcomes map to Spring exceptions: {@code Rejected} →
 *       {@link BadCredentialsException} / {@link DisabledException}.</li>
 *   <li>{@code Verified} outcomes return an authenticated
 *       {@link PasswordAuthenticationToken} carrying User principal +
 *       authorities + {@code requiresSecondFactor} hint.</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
class PasswordAuthenticationProviderTest {

    @Mock private PasswordValidator validator;
    @Mock private UserRepository userRepository;

    private PasswordAuthenticationProvider provider;

    @BeforeEach
    void setUp() {
        provider = new PasswordAuthenticationProvider(validator, userRepository);
    }

    private PasswordAuthenticationToken token(String email, String password) {
        return PasswordAuthenticationToken.unauthenticated(email, password, AuthContext.empty());
    }

    private User user(boolean active) {
        return User.builder()
                .id(1L)
                .email("u@test.com")
                .passwordHash("hash")
                .role(UserRole.PLAYER)
                .isActive(active)
                .failedLoginAttempts(0)
                .tokenVersion(0)
                .build();
    }

    @Test
    @DisplayName("supports(): accepts PasswordAuthenticationToken subclasses")
    void supportsPasswordToken() {
        assertTrue(provider.supports(PasswordAuthenticationToken.class));
    }

    @Test
    @DisplayName("supports(): rejects generic UsernamePasswordAuthenticationToken")
    void doesNotSupportGenericSpringToken() {
        assertFalse(provider.supports(UsernamePasswordAuthenticationToken.class));
    }

    @Test
    @DisplayName("Locked account throws LockedException WITHOUT invoking the validator")
    void lockedAccountThrowsWithoutInvokingValidator() {
        User u = user(true);
        u.setFailedLoginAttempts(5);
        u.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        LockedException ex = assertThrows(LockedException.class,
                () -> provider.authenticate(token("u@test.com", "pw")));

        assertTrue(ex.getMessage().contains("locked-until:"),
                "Lockout message must include retry marker for the HTTP mapper");
        verify(validator, never()).validate(any());
    }

    @Test
    @DisplayName("Lockout expired in the past — validator IS invoked (happy path still works)")
    void expiredLockoutLetsValidationProceed() {
        User u = user(true);
        u.setFailedLoginAttempts(5);
        u.setLockedUntil(LocalDateTime.now().minusMinutes(1)); // expired
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(u, AuthMethod.PASSWORD, false));

        Authentication result = provider.authenticate(token("u@test.com", "pw"));

        assertTrue(result.isAuthenticated());
        verify(validator).validate(any(PasswordCredential.class));
    }

    @Test
    @DisplayName("User not found in DB — validator still called, bad-credentials thrown")
    void userNotFound_validatorInvoked_badCredentials() {
        when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.INVALID_CREDENTIALS));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(token("missing@test.com", "pw")));
    }

    @Test
    @DisplayName("Rejected(INVALID_CREDENTIALS) maps to BadCredentialsException")
    void invalidCredentialsMapsToBadCredentialsException() {
        User u = user(true);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.INVALID_CREDENTIALS));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(token("u@test.com", "wrong")));
    }

    @Test
    @DisplayName("Rejected(ACCOUNT_DEACTIVATED) maps to DisabledException")
    void deactivatedMapsToDisabledException() {
        User u = user(false);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.ACCOUNT_DEACTIVATED));

        assertThrows(DisabledException.class,
                () -> provider.authenticate(token("u@test.com", "pw")));
    }

    @Test
    @DisplayName("Rejected(UNKNOWN_PRINCIPAL) maps to BadCredentialsException (no enumeration)")
    void unknownPrincipalMapsToBadCredentials() {
        when(userRepository.findByEmail("any@test.com")).thenReturn(Optional.empty());
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.UNKNOWN_PRINCIPAL));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(token("any@test.com", "pw")));
    }

    @Test
    @DisplayName("Verified(method=PASSWORD, requires2fa=false) returns authenticated token")
    void verifiedReturnsAuthenticatedTokenWithAuthorities() {
        User u = user(true);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(u, AuthMethod.PASSWORD, false));

        Authentication result = provider.authenticate(token("u@test.com", "pw"));

        assertTrue(result.isAuthenticated());
        assertInstanceOf(PasswordAuthenticationToken.class, result);
        PasswordAuthenticationToken pat = (PasswordAuthenticationToken) result;
        assertEquals(u, pat.getPrincipal());
        assertEquals(AuthMethod.PASSWORD, pat.getAuthMethod());
        assertFalse(pat.isRequiresSecondFactor());
        assertTrue(pat.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_PLAYER")));
        // Credentials wiped — no plaintext-password leak through Authentication object
        assertNull(pat.getCredentials());
    }

    @Test
    @DisplayName("Verified(requires2fa=true) carries the step-up hint for the facade")
    void verifiedWith2faSetsRequiresSecondFactorHint() {
        User u = user(true);
        u.setTwoFactorEnabled(true);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(u, AuthMethod.PASSWORD, true));

        Authentication result = provider.authenticate(token("u@test.com", "pw"));

        assertTrue(result.isAuthenticated());
        assertTrue(((PasswordAuthenticationToken) result).isRequiresSecondFactor());
    }

    @Test
    @DisplayName("Null-role user authenticates (e.g. signup pre-role-selection) with empty authorities")
    void nullRoleUserAuthenticatesWithEmptyAuthorities() {
        User u = user(true);
        u.setRole(null);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        when(validator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(u, AuthMethod.PASSWORD, false));

        Authentication result = provider.authenticate(token("u@test.com", "pw"));

        assertTrue(result.isAuthenticated());
        assertTrue(result.getAuthorities().isEmpty(),
                "A user who hasn't chosen a role yet carries no authorities "
                        + "(matches CustomUserDetailsService behaviour).");
    }
}
