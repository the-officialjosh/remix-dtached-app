package com.dtached.auth.facade.impl;

import com.dtached.auth.facade.AccountLinkRequiredException;
import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.AuthProviderMisregistrationException;
import com.dtached.auth.facade.AuthResult;
import com.dtached.auth.facade.OAuthCredential;
import com.dtached.auth.facade.OAuthProvider;
import com.dtached.auth.facade.PasswordCredential;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.auth.facade.TwoFactorMethod;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.auth.spring.jwt.DtachedJwtEncoder;
import com.dtached.auth.spring.token.OAuthAuthenticationToken;
import com.dtached.auth.spring.token.PasswordAuthenticationToken;
import com.dtached.auth.spring.token.TotpAuthenticationToken;
import com.dtached.auth.spring.token.WebAuthnAuthenticationToken;
import com.dtached.model.RefreshToken;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.RefreshTokenRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

/**
 * Tests for {@link DefaultAuthenticationFacade} after RFC E Phase 3 —
 * every credential type routes through Spring Security's
 * {@link AuthenticationManager}. There is no longer a registry-driven
 * legacy path.
 *
 * <p>Lockout / tracking are driven by event listeners
 * ({@code LockoutEventListener}, {@code LoginTrackingListener}), exercised
 * in their own test classes.
 */
class DefaultAuthenticationFacadeTest {

    private UserRepository userRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private AuthenticationManager authenticationManager;
    private DtachedJwtEncoder jwtEncoder;
    private AuditService auditService;

    private DefaultAuthenticationFacade facade;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        authenticationManager = mock(AuthenticationManager.class);
        jwtEncoder = mock(DtachedJwtEncoder.class);
        auditService = mock(AuditService.class);

        facade = new DefaultAuthenticationFacade(
                userRepository, refreshTokenRepository, authenticationManager, jwtEncoder, auditService);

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
        assertTrue(lockedOut.retryAfter().isAfter(java.time.Instant.now().plusSeconds(14 * 60)));
    }

    // ───────────────────────── TOTP branch ─────────────────────────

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

    // ───────────────────────── WebAuthn branch ─────────────────────────

    @Test
    @DisplayName("WebAuthn happy path — AuthenticationManager returns authed token, facade mints JWT")
    void webauthnHappyPathIssuesTokens() {
        WebAuthnAuthenticationToken authed = WebAuthnAuthenticationToken.authenticated(
                user, AuthContext.empty(), AuthMethod.WEBAUTHN,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any(WebAuthnAuthenticationToken.class))).thenReturn(authed);

        AuthResult result = facade.authenticate(
                new WebAuthnCredential("challenge-id", "{}", AuthContext.empty()));

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals(AuthMethod.WEBAUTHN, a.method());
    }

    @Test
    @DisplayName("WebAuthn assertion failure (BadCredentials) → Failed(INVALID_CREDENTIALS)")
    void webauthnBadAssertionMapsToFailed() {
        when(authenticationManager.authenticate(any(WebAuthnAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Invalid passkey assertion"));

        AuthResult result = facade.authenticate(
                new WebAuthnCredential("challenge-id", "{}", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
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

    /**
     * #356: every successful password login MUST generate an AUTH_SUCCESS
     * audit row so security investigations (who logged in from where, how
     * many failed attempts before success) have a persistent trail —
     * SLF4J info logs alone don't survive a log-rotation window.
     */
    @Test
    @DisplayName("#356 — password success wires AUTH_SUCCESS audit call")
    void passwordSuccessAuditsAuthSuccess() {
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(), AuthMethod.PASSWORD, false);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_SUCCESS"), eq(1L), any(), anyString());
    }

    /**
     * #356: password failure (bad credentials) MUST generate an AUTH_FAILED
     * audit row keyed on the user (if resolvable) with the reason in the
     * snapshot — supports "N failed attempts from these IPs in a window"
     * queries during incident response.
     */
    @Test
    @DisplayName("#356 — password bad-credentials failure wires AUTH_FAILED audit call")
    void passwordFailureAuditsAuthFailed() {
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("nope"));

        facade.authenticate(new PasswordCredential("p@test.com", "wrong", AuthContext.empty()));

        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_FAILED"), eq(1L), any(), anyString());
    }

    /**
     * #405: OAuth (Google) success MUST generate an AUTH_SUCCESS audit row
     * with method=OAUTH_GOOGLE so the security trail covers non-password logins.
     */
    @Test
    @DisplayName("#405 — OAuth success wires AUTH_SUCCESS audit call with method=OAUTH_GOOGLE")
    void oauthSuccessAuditsAuthSuccess() {
        OAuthAuthenticationToken authed = OAuthAuthenticationToken.authenticated(
                user, OAuthProvider.GOOGLE, AuthContext.empty(), AuthMethod.OAUTH_GOOGLE,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new OAuthCredential(OAuthProvider.GOOGLE, "id-token", AuthContext.empty()));

        verify(auditService).buildSnapshot("method", "OAUTH_GOOGLE");
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_SUCCESS"), eq(1L), any(),
                contains("OAUTH_GOOGLE"));
    }

    /**
     * #405: TOTP step-up success MUST generate an AUTH_SUCCESS audit row
     * with method=TOTP so the security trail covers second-factor completions.
     */
    @Test
    @DisplayName("#405 — TOTP success wires AUTH_SUCCESS audit call with method=TOTP")
    void totpSuccessAuditsAuthSuccess() {
        TotpAuthenticationToken authed = TotpAuthenticationToken.authenticated(
                user, AuthContext.empty(), AuthMethod.TOTP,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new TotpStepUpCredential("pending-tok", "123456", AuthContext.empty()));

        verify(auditService).buildSnapshot("method", "TOTP");
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_SUCCESS"), eq(1L), any(),
                contains("TOTP"));
    }

    /**
     * #405: WebAuthn assertion success MUST generate an AUTH_SUCCESS audit row
     * with method=WEBAUTHN so the security trail covers passkey logins.
     */
    @Test
    @DisplayName("#405 — WebAuthn success wires AUTH_SUCCESS audit call with method=WEBAUTHN")
    void webauthnSuccessAuditsAuthSuccess() {
        WebAuthnAuthenticationToken authed = WebAuthnAuthenticationToken.authenticated(
                user, AuthContext.empty(), AuthMethod.WEBAUTHN,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new WebAuthnCredential("challenge-id", "{}", AuthContext.empty()));

        verify(auditService).buildSnapshot("method", "WEBAUTHN");
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_SUCCESS"), eq(1L), any(),
                contains("WEBAUTHN"));
    }

    /**
     * #388: if a misregistered provider returns a vanilla Spring auth
     * instead of a {@link com.dtached.auth.spring.token.FacadeAuthenticationToken},
     * the facade must fail loud instead of silently defaulting AuthMethod to
     * PASSWORD and leaking corrupted audit rows. The dedicated exception
     * extends {@link RuntimeException} (not {@code IllegalStateException}) so
     * {@code GlobalExceptionHandler} maps it to HTTP 500 with a generic
     * message — the offending class name goes to logs, not the client.
     */
    @Test
    @DisplayName("#388 — non-FacadeAuthenticationToken return throws AuthProviderMisregistrationException")
    void nonFacadeAuthenticationTokenThrows() {
        UsernamePasswordAuthenticationToken vanilla = new UsernamePasswordAuthenticationToken(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any())).thenReturn(vanilla);

        AuthProviderMisregistrationException ex = assertThrows(
                AuthProviderMisregistrationException.class,
                () -> facade.authenticate(new PasswordCredential("p@test.com", "pw", AuthContext.empty())));
        assertTrue(ex.getMessage().contains("FacadeAuthenticationToken"),
                "expected error to name the marker interface, got: " + ex.getMessage());
    }

    /**
     * #214: the OAuth provider throws {@link AccountLinkRequiredException} when
     * a Google login would silently link to a password account of the same
     * email. The facade must catch that specific subclass ahead of the generic
     * {@code BadCredentialsException} branch so the reason survives to the
     * client as {@code ACCOUNT_LINK_REQUIRED} / message-key
     * {@code auth.oauth.link-required} — a generic INVALID_CREDENTIALS here
     * would mask the takeover attempt and hide the "link from settings" guidance.
     */
    @Test
    @DisplayName("#214 — AccountLinkRequiredException maps to Failed(ACCOUNT_LINK_REQUIRED) with audit row")
    void oauthLinkRequiredMapsToFailed() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new AccountLinkRequiredException(
                        "Existing password account with this email; explicit link required"));

        AuthResult result = facade.authenticate(
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.ACCOUNT_LINK_REQUIRED, failed.reason());
        assertEquals("auth.oauth.link-required", failed.userMessageKey());
        verify(auditService).logAction(
                eq("USER"), any(), eq("AUTH_FAILED"), any(), any(),
                contains("ACCOUNT_LINK_REQUIRED"));
    }
}
