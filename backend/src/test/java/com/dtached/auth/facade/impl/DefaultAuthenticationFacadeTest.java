package com.dtached.auth.facade.impl;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthCredential;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.AuthResult;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.PasswordCredential;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.auth.facade.TwoFactorMethod;
import com.dtached.model.RefreshToken;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.RefreshTokenRepository;
import com.dtached.repository.UserRepository;
import com.dtached.security.JwtService;
import com.dtached.service.EmailService;
import com.dtached.service.LoginTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DefaultAuthenticationFacadeTest {

    private UserRepository userRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private JwtService jwtService;
    private EmailService emailService;
    private LoginTrackingService loginTrackingService;
    private CredentialValidator<PasswordCredential> passwordValidator;
    private CredentialValidator<TotpStepUpCredential> totpValidator;

    private DefaultAuthenticationFacade facade;
    private User user;

    @BeforeEach
    @SuppressWarnings({"unchecked"})
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        jwtService = mock(JwtService.class);
        emailService = mock(EmailService.class);
        loginTrackingService = mock(LoginTrackingService.class);
        passwordValidator = mock(CredentialValidator.class);
        totpValidator = mock(CredentialValidator.class);

        doReturn(PasswordCredential.class).when(passwordValidator).supports();
        doReturn(TotpStepUpCredential.class).when(totpValidator).supports();

        Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> registry = new HashMap<>();
        registry.put(PasswordCredential.class, passwordValidator);
        registry.put(TotpStepUpCredential.class, totpValidator);

        facade = new DefaultAuthenticationFacade(
                registry, userRepository, refreshTokenRepository,
                jwtService, emailService, loginTrackingService);

        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .passwordHash("hash")
                .role(UserRole.PLAYER)
                .isActive(true)
                .failedLoginAttempts(0)
                .tokenVersion(0)
                .build();

        when(jwtService.generateToken(anyString(), anyString(), anyInt())).thenReturn("access-jwt");
        when(jwtService.generateRefreshToken()).thenReturn("refresh-str");
        when(jwtService.getRefreshExpirationMs()).thenReturn(604800000L);
        when(jwtService.getAccessExpirationMs()).thenReturn(3600000L);
    }

    // ─── Happy-path password login ───

    @Test
    void authenticate_password_returnsAuthenticated_andIssuesTokens() {
        var credential = new PasswordCredential("p@test.com", "pw", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.PASSWORD, false))
                .when(passwordValidator).validate(any());

        AuthResult result = facade.authenticate(credential);

        var authed = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", authed.accessToken());
        assertEquals("refresh-str", authed.refreshToken());
        assertEquals(AuthMethod.PASSWORD, authed.method());
        assertNotNull(authed.response());
        assertEquals("p@test.com", authed.response().getEmail());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
        verify(loginTrackingService).trackFacadeLogin(eq(user), any(), eq(AuthMethod.PASSWORD));
    }

    // ─── Step-up for 2FA-enabled users ───

    @Test
    void authenticate_password_returnsTwoFactorRequired_when2faEnabled() {
        user.setTwoFactorEnabled(true);
        var credential = new PasswordCredential("p@test.com", "pw", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.PASSWORD, true))
                .when(passwordValidator).validate(any());
        when(jwtService.generatePendingAuthToken("p@test.com")).thenReturn("pending-token");

        AuthResult result = facade.authenticate(credential);

        var twoFactor = assertInstanceOf(AuthResult.TwoFactorRequired.class, result);
        assertEquals("pending-token", twoFactor.pendingAuthToken());
        assertEquals("p@test.com", twoFactor.email());
        assertTrue(twoFactor.availableMethods().contains(TwoFactorMethod.TOTP));
        // CRITICAL: no access token, no refresh token, no session tracked
        verify(jwtService, never()).generateToken(anyString(), anyString(), anyInt());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    // ─── Lockout engagement ───

    @Test
    void authenticate_password_incrementsFailedAttempts_onReject() {
        user.setFailedLoginAttempts(2);
        var credential = new PasswordCredential("p@test.com", "wrong", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS))
                .when(passwordValidator).validate(any());

        AuthResult result = facade.authenticate(credential);

        assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(3, user.getFailedLoginAttempts());
        verify(userRepository).save(user);
    }

    @Test
    void authenticate_password_locksAccount_afterFifthFailedAttempt() {
        user.setFailedLoginAttempts(4);
        var credential = new PasswordCredential("p@test.com", "wrong", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS))
                .when(passwordValidator).validate(any());

        facade.authenticate(credential);

        assertEquals(5, user.getFailedLoginAttempts());
        assertNotNull(user.getLockedUntil());
        assertTrue(user.getLockedUntil().isAfter(LocalDateTime.now()));
    }

    @Test
    void authenticate_password_returnsLockedOut_whenAccountAlreadyLocked() {
        user.setFailedLoginAttempts(5);
        user.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        var credential = new PasswordCredential("p@test.com", "pw", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        AuthResult result = facade.authenticate(credential);

        var lockedOut = assertInstanceOf(AuthResult.LockedOut.class, result);
        assertEquals(5, lockedOut.failedAttempts());
        // Validator is NEVER called — no bcrypt work on locked accounts
        verify(passwordValidator, never()).validate(any());
    }

    @Test
    void authenticate_password_resetsFailedAttempts_onSuccess() {
        user.setFailedLoginAttempts(3);
        var credential = new PasswordCredential("p@test.com", "pw", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.PASSWORD, false))
                .when(passwordValidator).validate(any());

        facade.authenticate(credential);

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
    }

    // ─── Failed outcome semantics ───

    @Test
    void authenticate_returnsFailed_withReason_onReject() {
        var credential = new PasswordCredential("p@test.com", "pw", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS))
                .when(passwordValidator).validate(any());

        AuthResult result = facade.authenticate(credential);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
        assertNotNull(failed.userMessageKey());
    }

    @Test
    void authenticate_returnsFailed_whenNoValidatorRegistered() {
        // Build a facade without TOTP validator
        Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> smallRegistry =
                new HashMap<>();
        smallRegistry.put(PasswordCredential.class, passwordValidator);
        var smallFacade = new DefaultAuthenticationFacade(
                smallRegistry, userRepository, refreshTokenRepository,
                jwtService, emailService, loginTrackingService);

        AuthResult result = smallFacade.authenticate(
                new TotpStepUpCredential("tok", "123456", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.AUTH_METHOD_UNAVAILABLE, failed.reason());
    }

    // ─── Refresh flow ───

    @Test
    void refresh_returnsFailed_whenTokenBlank() {
        AuthResult result = facade.refresh("", AuthContext.empty());
        assertInstanceOf(AuthResult.Failed.class, result);
    }

    @Test
    void refresh_returnsFailed_whenTokenNotFound() {
        when(refreshTokenRepository.findByToken("bad")).thenReturn(Optional.empty());
        AuthResult result = facade.refresh("bad", AuthContext.empty());
        assertInstanceOf(AuthResult.Failed.class, result);
    }

    @Test
    void refresh_rotatesToken_andIssuesNewAccessToken() {
        RefreshToken rt = RefreshToken.builder()
                .token("old")
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByToken("old")).thenReturn(Optional.of(rt));

        AuthResult result = facade.refresh("old", AuthContext.empty());

        var authed = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", authed.accessToken());
        assertEquals("refresh-str", authed.refreshToken());
        assertTrue(Boolean.TRUE.equals(rt.getRevoked()));
        // Save called twice: once to revoke the old token, once to persist the new one.
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    // ─── Logout ───

    @Test
    void logout_revokesRefreshToken() {
        facade.logout("tok", AuthContext.empty());
        verify(refreshTokenRepository).revokeByToken("tok");
    }

    @Test
    void logout_silentNoOp_whenTokenBlank() {
        facade.logout("", AuthContext.empty());
        facade.logout(null, AuthContext.empty());
        verifyNoInteractions(refreshTokenRepository);
    }

    // ─── Login tracking failure does NOT block login ───

    @Test
    void authenticate_successOnTrackFailure() {
        var credential = new PasswordCredential("p@test.com", "pw", AuthContext.empty());
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        doReturn(new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.PASSWORD, false))
                .when(passwordValidator).validate(any());
        doThrow(new RuntimeException("db down")).when(loginTrackingService)
                .trackFacadeLogin(any(), any(), any());

        AuthResult result = facade.authenticate(credential);

        assertInstanceOf(AuthResult.Authenticated.class, result);
    }
}
