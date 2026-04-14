package com.dtached.auth.facade.impl;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthCredential;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.AuthResult;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.PasswordCredential;
import com.dtached.auth.facade.validator.PasswordValidator;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.auth.facade.TwoFactorMethod;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.auth.spring.jwt.DtachedJwtEncoder;
import com.dtached.auth.spring.token.PasswordAuthenticationToken;
import com.dtached.auth.spring.token.TotpAuthenticationToken;
import com.dtached.model.RefreshToken;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.RefreshTokenRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.LoginTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Tests for {@link DefaultAuthenticationFacade} in the RFC E Phase 1 hybrid
 * mode.
 *
 * <ul>
 *   <li>{@link PasswordCredential} branch: mocks {@link AuthenticationManager}
 *       directly. Lockout / tracking are now driven by event listeners — they
 *       are tested in {@link com.dtached.auth.spring.events.LockoutEventListenerTest}
 *       and {@link com.dtached.auth.spring.events.LoginTrackingListenerTest},
 *       not here.</li>
 *   <li>Other credential branches (TOTP here as the representative) still use
 *       the legacy validator registry while we're in hybrid mode.</li>
 * </ul>
 */
class DefaultAuthenticationFacadeTest {

    private UserRepository userRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private AuthenticationManager authenticationManager;
    private DtachedJwtEncoder jwtEncoder;
    private LoginTrackingService loginTrackingService;
    private PasswordValidator passwordValidator;
    private Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> registry;

    private DefaultAuthenticationFacade facade;
    private User user;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        authenticationManager = mock(AuthenticationManager.class);
        jwtEncoder = mock(DtachedJwtEncoder.class);
        loginTrackingService = mock(LoginTrackingService.class);
        passwordValidator = mock(PasswordValidator.class);

        doReturn(PasswordCredential.class).when(passwordValidator).supports();

        // Flag-off and WebAuthn still flow through the registry-driven branch.
        // Only PasswordValidator is registered here; OAuth/TOTP go via
        // AuthenticationManager, so their registry entries aren't exercised.
        registry = new HashMap<>();
        registry.put(PasswordCredential.class, passwordValidator);

        facade = new DefaultAuthenticationFacade(
                registry, userRepository, refreshTokenRepository,
                authenticationManager, jwtEncoder, loginTrackingService, true);

        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .passwordHash("hash")
                .role(UserRole.PLAYER)
                .isActive(true)
                .failedLoginAttempts(0)
                .tokenVersion(0)
                .build();

        when(jwtEncoder.issueAccessToken(any(User.class))).thenReturn("access-jwt");
        when(jwtEncoder.issueRefreshToken()).thenReturn("refresh-str");
        when(jwtEncoder.getAccessExpirationMs()).thenReturn(3_600_000L);
        when(jwtEncoder.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(jwtEncoder.getPendingAuthTtl()).thenReturn(Duration.ofMinutes(5));
        when(jwtEncoder.issuePendingAuthToken(anyString())).thenReturn("pending-token");
    }

    // ───────────────────────── password branch ─────────────────────────

    @Test
    @DisplayName("Password happy path — AuthenticationManager returns authed token, facade mints JWT")
    void passwordHappyPathIssuesTokens() {
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(), AuthMethod.PASSWORD, false);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", a.accessToken());
        assertEquals("refresh-str", a.refreshToken());
        assertEquals(AuthMethod.PASSWORD, a.method());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
        // Login tracking is now in LoginTrackingListener — the facade no longer calls the service itself.
        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    @Test
    @DisplayName("Password requires2fa=true → issues pending-auth token, no access token")
    void passwordStepUpIssuesPendingAuthToken() {
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(), AuthContext.empty(), AuthMethod.PASSWORD, true);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var twoFactor = assertInstanceOf(AuthResult.TwoFactorRequired.class, result);
        assertEquals("pending-token", twoFactor.pendingAuthToken());
        assertEquals("p@test.com", twoFactor.email());
        assertTrue(twoFactor.availableMethods().contains(TwoFactorMethod.TOTP));
        verify(jwtEncoder, never()).issueAccessToken(any());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("BadCredentialsException → AuthResult.Failed(INVALID_CREDENTIALS)")
    void badCredentialsMapsToFailed() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad"));

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "wrong", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
        assertEquals("auth.invalid-credentials", failed.userMessageKey());
    }

    @Test
    @DisplayName("DisabledException → AuthResult.Failed(ACCOUNT_DEACTIVATED)")
    void disabledMapsToFailed() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new DisabledException("Account is deactivated"));

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.ACCOUNT_DEACTIVATED, failed.reason());
    }

    @Test
    @DisplayName("LockedException → AuthResult.LockedOut with retryAfter parsed from message")
    void lockedMapsToLockedOutWithRetryAfter() {
        LocalDateTime lockedUntil = LocalDateTime.now().plusMinutes(13);
        when(authenticationManager.authenticate(any()))
                .thenThrow(new LockedException("locked-until:" + lockedUntil));
        user.setFailedLoginAttempts(5);
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var lockedOut = assertInstanceOf(AuthResult.LockedOut.class, result);
        assertEquals(5, lockedOut.failedAttempts());
        // retry should be within 5 seconds of the parsed instant
        long delta = Math.abs(lockedOut.retryAfter().getEpochSecond()
                - lockedUntil.atZone(java.time.ZoneId.systemDefault()).toInstant().getEpochSecond());
        assertTrue(delta < 5, "retry-after should match the parsed instant");
    }

    @Test
    @DisplayName("LockedException with malformed message → retryAfter defaults to now+15min")
    void lockedWithMalformedMessageFallsBackTo15Minutes() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new LockedException("some-other-message"));
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.empty());

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var lockedOut = assertInstanceOf(AuthResult.LockedOut.class, result);
        // default fallback is 15 minutes — check it is at least 14 min into future
        assertTrue(lockedOut.retryAfter().isAfter(java.time.Instant.now().plusSeconds(14 * 60)));
    }

    // ────────────────── flag off (app.auth.spring-security-enabled=false) ──────────────────

    @Test
    @DisplayName("Flag off: PasswordCredential routes through legacy PasswordValidator, AuthenticationManager is skipped")
    void flagOffPasswordRoutesThroughLegacyValidator() {
        DefaultAuthenticationFacade legacyFacade = new DefaultAuthenticationFacade(
                registry, userRepository, refreshTokenRepository,
                authenticationManager, jwtEncoder, loginTrackingService, false);
        doReturn(new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.PASSWORD, false))
                .when(passwordValidator).validate(any());

        AuthResult result = legacyFacade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", a.accessToken());
        assertEquals(AuthMethod.PASSWORD, a.method());
        verify(passwordValidator).validate(any());
        verify(authenticationManager, never()).authenticate(any());
        // Legacy branch tracks login via facade
        verify(loginTrackingService).trackFacadeLogin(eq(user), any(), eq(AuthMethod.PASSWORD));
    }

    @Test
    @DisplayName("Flag off: requires2fa=true → TwoFactorRequired, no access token minted")
    void flagOffPasswordRequires2faIssuesPendingAuth() {
        DefaultAuthenticationFacade legacyFacade = new DefaultAuthenticationFacade(
                registry, userRepository, refreshTokenRepository,
                authenticationManager, jwtEncoder, loginTrackingService, false);
        doReturn(new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.PASSWORD, true))
                .when(passwordValidator).validate(any());

        AuthResult result = legacyFacade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var twoFactor = assertInstanceOf(AuthResult.TwoFactorRequired.class, result);
        assertEquals("pending-token", twoFactor.pendingAuthToken());
        assertTrue(twoFactor.availableMethods().contains(TwoFactorMethod.TOTP));
        verify(jwtEncoder, never()).issueAccessToken(any());
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    @DisplayName("Flag off: validator Rejected → Failed, AuthenticationManager still skipped")
    void flagOffPasswordRejectedMapsToFailed() {
        DefaultAuthenticationFacade legacyFacade = new DefaultAuthenticationFacade(
                registry, userRepository, refreshTokenRepository,
                authenticationManager, jwtEncoder, loginTrackingService, false);
        doReturn(new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.INVALID_CREDENTIALS))
                .when(passwordValidator).validate(any());

        AuthResult result = legacyFacade.authenticate(
                new PasswordCredential("p@test.com", "wrong", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
        verify(authenticationManager, never()).authenticate(any());
    }

    // ───────────────────────── TOTP branch (AuthenticationManager) ─────────────────────────

    @Test
    @DisplayName("TOTP step-up — AuthenticationManager returns authed token, facade mints JWT")
    void totpHappyPathIssuesTokens() {
        TotpAuthenticationToken authed = TotpAuthenticationToken.authenticated(
                user, AuthContext.empty(), AuthMethod.TOTP,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any(TotpAuthenticationToken.class))).thenReturn(authed);

        AuthResult result = facade.authenticate(
                new TotpStepUpCredential("pending-tok", "123456", AuthContext.empty()));

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals(AuthMethod.TOTP, a.method());
        // Login tracking lives on the event listener path — facade no longer calls it directly.
        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    @Test
    @DisplayName("TOTP rejected by provider (BadCredentials) → Failed(INVALID_CREDENTIALS)")
    void totpBadCredentialsMapsToFailed() {
        when(authenticationManager.authenticate(any(TotpAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Invalid TOTP code"));

        AuthResult result = facade.authenticate(
                new TotpStepUpCredential("pending-tok", "wrong", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
    }

    // ──────────────── WebAuthn legacy branch — missing registry entry  ────────────────

    @Test
    @DisplayName("WebAuthn with no validator registered → Failed(AUTH_METHOD_UNAVAILABLE)")
    void webauthnWithoutValidatorMapsToFailed() {
        // Registry has PasswordValidator only; WebAuthn falls through to legacy and
        // finds no validator. Guards against misconfigured Spring context.
        AuthResult result = facade.authenticate(
                new WebAuthnCredential("challenge-id", "{}", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.AUTH_METHOD_UNAVAILABLE, failed.reason());
    }

    // ───────────────────────── refresh + logout ─────────────────────────

    @Test
    @DisplayName("Refresh with blank token → Failed")
    void refreshBlankTokenFails() {
        AuthResult result = facade.refresh("", AuthContext.empty());
        assertInstanceOf(AuthResult.Failed.class, result);
    }

    @Test
    @DisplayName("Refresh with unknown token → Failed")
    void refreshUnknownTokenFails() {
        when(refreshTokenRepository.findByToken("bad")).thenReturn(Optional.empty());
        AuthResult result = facade.refresh("bad", AuthContext.empty());
        assertInstanceOf(AuthResult.Failed.class, result);
    }

    @Test
    @DisplayName("Refresh happy path rotates tokens")
    void refreshHappyPathRotates() {
        RefreshToken rt = RefreshToken.builder()
                .token("old")
                .user(user)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByToken("old")).thenReturn(Optional.of(rt));

        AuthResult result = facade.refresh("old", AuthContext.empty());

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", a.accessToken());
        assertEquals("refresh-str", a.refreshToken());
        assertTrue(Boolean.TRUE.equals(rt.getRevoked()));
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    @DisplayName("Logout revokes the supplied refresh token")
    void logoutRevokesToken() {
        facade.logout("tok", AuthContext.empty());
        verify(refreshTokenRepository).revokeByToken("tok");
    }

    @Test
    @DisplayName("Logout with blank/null token is a silent no-op")
    void logoutBlankTokenNoop() {
        facade.logout("", AuthContext.empty());
        facade.logout(null, AuthContext.empty());
        verifyNoInteractions(refreshTokenRepository);
    }
}
