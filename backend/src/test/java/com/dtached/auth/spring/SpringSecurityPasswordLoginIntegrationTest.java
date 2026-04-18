package com.dtached.auth.spring;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.validator.PasswordValidator;
import com.dtached.auth.application.listener.LockoutEventListener;
import com.dtached.auth.application.listener.LoginTrackingListener;
import com.dtached.auth.infrastructure.security.PasswordAuthenticationProvider;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.application.service.EmailService;
import com.dtached.auth.application.service.LoginTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * End-to-end behavioural test that wires together Phase 1's Spring Security
 * pieces (without Boot context): ProviderManager → PasswordAuthenticationProvider
 * → PasswordValidator → LockoutEventListener + LoginTrackingListener.
 *
 * <p>Verifies three contracts from the plan's acceptance criteria:
 * <ol>
 *   <li>Happy-path password login: valid credentials → Spring returns an
 *       authenticated Authentication carrying the User + correct authorities.</li>
 *   <li>Failure path: 5 wrong attempts trip the lockout (counter increments,
 *       lockedUntil set on the 5th). 6th attempt throws LockedException
 *       BEFORE the validator runs.</li>
 *   <li>Success resets the lockout counter via the AuthenticationSuccessEvent
 *       path.</li>
 * </ol>
 *
 * <p>Uses a manual {@code ApplicationEventPublisher} on ProviderManager so the
 * listeners fire; this keeps the test independent of Spring Boot's bean
 * context (which the project's integration tests avoid because the Flyway
 * migrations use PostgreSQL syntax and need Testcontainers to run).
 */
@ExtendWith(MockitoExtension.class)
class SpringSecurityPasswordLoginIntegrationTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordValidator passwordValidator;
    @Mock private EmailService emailService;
    @Mock private LoginTrackingService loginTrackingService;

    private PasswordAuthenticationProvider provider;
    private LockoutEventListener lockoutListener;
    private LoginTrackingListener trackingListener;
    private AuthenticationManager authenticationManager;
    private User seedUser;

    @BeforeEach
    void setUp() {
        provider = new PasswordAuthenticationProvider(passwordValidator, userRepository);
        lockoutListener = new LockoutEventListener(userRepository, emailService);
        trackingListener = new LoginTrackingListener(loginTrackingService);

        ProviderManager pm = new ProviderManager(List.of(provider));
        pm.setEraseCredentialsAfterAuthentication(false);
        // Fire events through our listener set — mirrors Spring Boot wiring.
        pm.setAuthenticationEventPublisher(
                new org.springframework.security.authentication.DefaultAuthenticationEventPublisher(
                        event -> {
                            if (event instanceof AuthenticationSuccessEvent se) {
                                lockoutListener.onAuthenticationSuccess(se);
                                trackingListener.onAuthenticationSuccess(se);
                            } else if (event instanceof AuthenticationFailureBadCredentialsEvent fe) {
                                lockoutListener.onAuthenticationFailure(fe);
                            }
                        }));
        authenticationManager = pm;

        seedUser = User.builder()
                .id(1L)
                .email("end2end@test.com")
                .passwordHash("$hash")
                .role(UserRole.PLAYER)
                .isActive(true)
                .failedLoginAttempts(0)
                .tokenVersion(0)
                .build();
    }

    private com.dtached.auth.infrastructure.token.PasswordAuthenticationToken tokenFor(String pw) {
        return com.dtached.auth.infrastructure.token.PasswordAuthenticationToken.unauthenticated(
                "end2end@test.com", pw, AuthContext.empty());
    }

    @Test
    @DisplayName("Happy path: valid credentials → authenticated + login tracked + counter reset")
    void happyPathEndToEnd() {
        seedUser.setFailedLoginAttempts(2); // simulate prior bad attempts
        when(userRepository.findByEmail("end2end@test.com")).thenReturn(Optional.of(seedUser));
        when(passwordValidator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(seedUser, AuthMethod.PASSWORD, false));

        Authentication result = authenticationManager.authenticate(tokenFor("correct"));

        assertTrue(result.isAuthenticated());
        // Listener side-effects
        org.mockito.Mockito.verify(loginTrackingService)
                .trackFacadeLogin(any(User.class), any(), org.mockito.ArgumentMatchers.eq(AuthMethod.PASSWORD));
        // Counter reset via AuthenticationSuccessEvent
        assertEquals(0, seedUser.getFailedLoginAttempts());
        assertNull(seedUser.getLockedUntil());
    }

    @Test
    @DisplayName("Failure path: 5 bad attempts → lockedUntil set; 6th throws LockedException before validator runs")
    void fiveFailuresTripLockoutAndSixthIsBlockedPreValidator() {
        AtomicReference<Integer> repoCounterHolder = new AtomicReference<>(0);
        // Fresh snapshot each findByEmail — like a real repo would
        when(userRepository.findByEmail("end2end@test.com")).thenAnswer(inv -> {
            seedUser.setFailedLoginAttempts(repoCounterHolder.get());
            // Lockout timestamp if threshold reached
            if (repoCounterHolder.get() >= 5) {
                seedUser.setLockedUntil(LocalDateTime.now().plusMinutes(15));
            }
            return Optional.of(seedUser);
        });
        // Validator rejects every call (bad password)
        when(passwordValidator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS));
        // Each save mutates our shared counter
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            repoCounterHolder.set(u.getFailedLoginAttempts() != null ? u.getFailedLoginAttempts() : 0);
            return u;
        });

        // Fire 5 wrong attempts
        for (int i = 0; i < 5; i++) {
            final int attempt = i;
            Exception ex = assertThrows(AuthenticationException.class,
                    () -> authenticationManager.authenticate(tokenFor("wrong")),
                    "attempt #" + attempt + " should throw AuthenticationException");
            assertInstanceOf(BadCredentialsException.class, ex,
                    "attempt #" + attempt + " should throw BadCredentials, got " + ex.getClass().getSimpleName());
        }
        assertEquals(5, seedUser.getFailedLoginAttempts());
        assertNotNull(seedUser.getLockedUntil(),
                "After 5 failures the LockoutEventListener must set lockedUntil");

        // Sixth attempt — lockout pre-check must fire BEFORE the validator
        org.mockito.Mockito.clearInvocations(passwordValidator);
        assertThrows(LockedException.class,
                () -> authenticationManager.authenticate(tokenFor("whatever")));
        org.mockito.Mockito.verify(passwordValidator, org.mockito.Mockito.never())
                .validate(any(PasswordCredential.class));
    }

    @Test
    @DisplayName("After successful login, failed-counter is reset (AuthenticationSuccessEvent path)")
    void successResetsCounter() {
        seedUser.setFailedLoginAttempts(3);
        when(userRepository.findByEmail("end2end@test.com")).thenReturn(Optional.of(seedUser));
        when(passwordValidator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(seedUser, AuthMethod.PASSWORD, false));

        authenticationManager.authenticate(tokenFor("correct"));

        assertEquals(0, seedUser.getFailedLoginAttempts());
        assertNull(seedUser.getLockedUntil());
    }

    @Test
    @DisplayName("Step-up: 2FA-enabled user → authenticated token carries requires2fa flag")
    void stepUpFlagPropagatesToFacade() {
        seedUser.setTwoFactorEnabled(true);
        when(userRepository.findByEmail("end2end@test.com")).thenReturn(Optional.of(seedUser));
        when(passwordValidator.validate(any(PasswordCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(seedUser, AuthMethod.PASSWORD, true));

        Authentication result = authenticationManager.authenticate(tokenFor("correct"));

        assertTrue(result.isAuthenticated());
        var pat = (com.dtached.auth.infrastructure.token.PasswordAuthenticationToken) result;
        assertTrue(pat.isRequiresSecondFactor(),
                "2FA-enabled users propagate requires2fa=true so the facade "
                        + "issues a pending-auth token instead of an access token.");
        // Tracking listener should SKIP step-up (half-login)
        org.mockito.Mockito.verify(loginTrackingService, org.mockito.Mockito.never())
                .trackFacadeLogin(any(), any(), any());
    }
}
