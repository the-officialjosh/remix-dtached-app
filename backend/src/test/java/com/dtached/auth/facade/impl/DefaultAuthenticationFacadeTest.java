package com.dtached.auth.application.facade.impl;

import com.dtached.auth.application.facade.AccountLinkRequiredException;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthProviderMisregistrationException;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpLockedOutException;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.application.facade.TwoFactorMethod;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.NotificationPort;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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
    private OAuthTokenVerifier googleVerifier;
    private OAuthTokenVerifier appleVerifier;
    private NotificationPort notificationPort;

    private DefaultAuthenticationFacade facade;
    private User user;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        authenticationManager = mock(AuthenticationManager.class);
        jwtEncoder = mock(DtachedJwtEncoder.class);
        auditService = mock(AuditService.class);
        googleVerifier = mock(OAuthTokenVerifier.class);
        appleVerifier = mock(OAuthTokenVerifier.class);
        notificationPort = mock(NotificationPort.class);

        // Wire the verifiers so each supports its own provider only
        when(googleVerifier.supports(OAuthProvider.GOOGLE)).thenReturn(true);
        when(googleVerifier.supports(OAuthProvider.APPLE)).thenReturn(false);
        when(appleVerifier.supports(OAuthProvider.APPLE)).thenReturn(true);
        when(appleVerifier.supports(OAuthProvider.GOOGLE)).thenReturn(false);

        facade = new DefaultAuthenticationFacade(
                userRepository, refreshTokenRepository, authenticationManager, jwtEncoder,
                auditService, List.of(googleVerifier, appleVerifier), notificationPort);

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

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var lockedOut = assertInstanceOf(AuthResult.LockedOut.class, result);
        long delta = Math.abs(lockedOut.retryAfter().getEpochSecond()
                - lockedUntil.atZone(java.time.ZoneId.systemDefault()).toInstant().getEpochSecond());
        assertTrue(delta < 5, "retry-after should match the parsed instant");
    }

    @Test
    @DisplayName("LockedException with malformed message → retryAfter defaults to now+15min")
    void lockedWithMalformedMessageFallsBackTo15Minutes() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new LockedException("some-other-message"));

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

    /**
     * #357 — TOTP failure threshold reached: the provider throws
     * {@link TotpLockedOutException} (a subclass of BadCredentialsException),
     * and the facade must catch the subclass ahead of the generic
     * BadCredentialsException handler so the reason surfaces as
     * {@code TOTP_LOCKED_OUT} rather than the default INVALID_CREDENTIALS.
     */
    @Test
    @DisplayName("#357 — TotpLockedOutException maps to Failed(TOTP_LOCKED_OUT)")
    void totpLockedOutMapsToFailed() {
        when(authenticationManager.authenticate(any(TotpAuthenticationToken.class)))
                .thenThrow(new TotpLockedOutException("threshold reached"));

        AuthResult result = facade.authenticate(
                new TotpStepUpCredential("pending-tok", "000000", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.TOTP_LOCKED_OUT, failed.reason());
        assertEquals("auth.totp.locked-out", failed.userMessageKey());
        verify(auditService).logAction(
                eq("USER"), any(), eq("AUTH_FAILED"), any(), any(),
                contains("TOTP_LOCKED_OUT"));
    }

    /**
     * #357 — a fresh password success that transitions into the 2FA step-up
     * path MUST atomically reset the user's totp_failure_count. This is the
     * only safe reset point: inside TotpValidator the short-circuit fires before
     * any success path can run. Without this reset a previously-locked-out user
     * would be unable to complete a subsequent legitimate login.
     */
    @Test
    @DisplayName("#357 — password success with requires2fa calls atomic reset before issuing pending token")
    void passwordStepUpResetsTotpFailureCounter() {
        user.setTotpFailureCount(5);
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(), AuthContext.empty(), AuthMethod.PASSWORD, true);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        assertInstanceOf(AuthResult.TwoFactorRequired.class, result);
        assertEquals(0, user.getTotpFailureCount());
        verify(userRepository).resetTotpFailureCount(user.getId());
        verify(userRepository, never()).save(user);
    }

    /**
     * #357 — a password-only (no 2FA) success does NOT touch the counter —
     * there is no step-up session starting, so the counter should be left
     * in place for the 2FA-enabled branch of any OTHER user. Also makes
     * sure we don't accidentally write the user on every password login.
     */
    @Test
    @DisplayName("#357 — password success without requires2fa does not reset counter or save user")
    void passwordSuccessNoStepUpDoesNotResetTotpFailureCounter() {
        user.setTotpFailureCount(3);
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(), AuthMethod.PASSWORD, false);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        assertEquals(3, user.getTotpFailureCount());
        verify(userRepository, never()).resetTotpFailureCount(any());
        verify(userRepository, never()).save(user);
    }

    /**
     * #357 — avoid the unnecessary DB round-trip when the counter is already
     * zero at the start of a step-up flow (common case for all first-time
     * 2FA users).
     */
    @Test
    @DisplayName("#357 — step-up with zero totpFailureCount does not trigger atomic reset")
    void passwordStepUpWithZeroCounterSkipsSave() {
        user.setTotpFailureCount(0);
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(), AuthContext.empty(), AuthMethod.PASSWORD, true);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        verify(userRepository, never()).resetTotpFailureCount(any());
        verify(userRepository, never()).save(user);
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
                .familyId(UUID.randomUUID())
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

    /**
     * #357 — rotation must carry the parent token's familyId forward so a
     * later replay can revoke the chain. We capture the saved RefreshToken
     * and assert its familyId equals the parent's.
     */
    @Test
    @DisplayName("#357 — rotated refresh token inherits the parent familyId")
    void refreshRotationInheritsFamilyId() {
        UUID parentFamily = UUID.randomUUID();
        RefreshToken parent = RefreshToken.builder()
                .token("old")
                .user(user)
                .familyId(parentFamily)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByToken("old")).thenReturn(Optional.of(parent));

        facade.refresh("old", AuthContext.empty());

        org.mockito.ArgumentCaptor<RefreshToken> captor =
                org.mockito.ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, times(2)).save(captor.capture());
        // second save() is the newly-minted token
        RefreshToken rotated = captor.getAllValues().get(1);
        assertEquals(parentFamily, rotated.getFamilyId(),
                "rotated token must inherit the parent's familyId");
    }

    /**
     * #357 — replaying an already-revoked refresh token triggers family
     * revocation, an audit event, a user notification, and a Failed result
     * keyed on the replay-detected message key.
     */
    @Test
    @DisplayName("#357 — replayed revoked refresh token revokes family, audits, notifies")
    void refreshReplayTriggersFamilyRevocation() {
        UUID familyId = UUID.randomUUID();
        RefreshToken alreadyRotated = RefreshToken.builder()
                .token("stolen")
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true) // already rotated — this is the replay
                .build();
        when(refreshTokenRepository.findByToken("stolen")).thenReturn(Optional.of(alreadyRotated));
        when(refreshTokenRepository.revokeFamily(familyId)).thenReturn(2);

        AuthResult result = facade.refresh("stolen", AuthContext.empty());

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
        assertEquals("auth.refresh.replay-detected", failed.userMessageKey());

        verify(refreshTokenRepository).revokeFamily(familyId);
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("REFRESH_TOKEN_REPLAY_DETECTED"),
                eq(1L), any(), contains("family revoked"));
        verify(notificationPort).send(
                eq(1L), eq("SECURITY_ALERT"), anyString(), anyString(), isNull());
        // No new tokens should be issued on replay.
        verify(jwtEncoder, never()).issueAccessToken(any());
        verify(jwtEncoder, never()).issueRefreshToken();
    }

    /**
     * #357 — replay handling must be resilient: even if the family revocation
     * query throws (db error), the facade still returns the replay-detected
     * Failed result and still attempts the downstream audit + notification.
     * A thrown family-revoke must NOT short-circuit the user-visible reject
     * because from the attacker's point of view nothing should look different.
     */
    @Test
    @DisplayName("#357 — replay handler tolerates revokeFamily throwing; still audits + notifies")
    void refreshReplayToleratesRevokeFamilyError() {
        UUID familyId = UUID.randomUUID();
        RefreshToken alreadyRotated = RefreshToken.builder()
                .token("stolen")
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true)
                .build();
        when(refreshTokenRepository.findByToken("stolen")).thenReturn(Optional.of(alreadyRotated));
        when(refreshTokenRepository.revokeFamily(familyId))
                .thenThrow(new RuntimeException("db down"));

        AuthResult result = facade.refresh("stolen", AuthContext.empty());

        assertInstanceOf(AuthResult.Failed.class, result);
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("REFRESH_TOKEN_REPLAY_DETECTED"),
                eq(1L), any(), anyString());
        verify(notificationPort).send(
                eq(1L), eq("SECURITY_ALERT"), anyString(), anyString(), isNull());
    }

    /**
     * #357 — expired but not-revoked tokens fall through to the normal
     * invalid-refresh failure path, not replay detection (replay detection
     * keys on {@code revoked=true}).
     */
    @Test
    @DisplayName("#357 — expired (but not revoked) refresh token maps to Failed(invalid), not replay")
    void refreshExpiredNotReplay() {
        RefreshToken rt = RefreshToken.builder()
                .token("old")
                .user(user)
                .familyId(UUID.randomUUID())
                .expiresAt(LocalDateTime.now().minusDays(1))
                .revoked(false)
                .build();
        when(refreshTokenRepository.findByToken("old")).thenReturn(Optional.of(rt));

        AuthResult result = facade.refresh("old", AuthContext.empty());

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals("auth.refresh.invalid", failed.userMessageKey());
        verify(refreshTokenRepository, never()).revokeFamily(any());
        verify(notificationPort, never()).send(any(), anyString(), anyString(), anyString(), any());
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

        facade.authenticate(new OAuthCredential(OAuthProvider.GOOGLE, "id-token", null, null, AuthContext.empty()));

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
     * instead of a {@link com.dtached.auth.infrastructure.token.FacadeAuthenticationToken},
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
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.ACCOUNT_LINK_REQUIRED, failed.reason());
        assertEquals("auth.oauth.link-required", failed.userMessageKey());
        verify(auditService).logAction(
                eq("USER"), any(), eq("AUTH_FAILED"), any(), any(),
                contains("ACCOUNT_LINK_REQUIRED"));
    }

    // ─── AUTH_FAILED entityId enrichment — ACCOUNT_LINK_REQUIRED (#463) ───

    /**
     * #463: when {@link AccountLinkRequiredException} carries a {@code targetEmail}
     * (two-arg constructor, populated by OAuthAuthenticationProvider since #410),
     * the facade MUST resolve that email to a userId and write a non-null
     * {@code entityId} on the AUTH_FAILED audit row. This is the primary regression
     * guard — reverting the {@code e.getTargetEmail()} preference at line 143
     * of DefaultAuthenticationFacade would cause this test to fail.
     */
    @Test
    @DisplayName("#463 — two-arg AccountLinkRequiredException resolves entityId and audits AUTH_FAILED with non-null id")
    void oauthLinkRequired_withTargetEmail_resolvesEntityIdAndAuditsAuthFailed() {
        User existingUser = User.builder().id(123L).email("existing@example.com").build();
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existingUser));
        when(authenticationManager.authenticate(any()))
                .thenThrow(new AccountLinkRequiredException(
                        "link required", "existing@example.com"));

        AuthResult result = facade.authenticate(
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.ACCOUNT_LINK_REQUIRED, failed.reason());

        // entityId must be the resolved user id (123L), not null
        verify(auditService).logAction(
                eq("USER"), eq(123L), eq("AUTH_FAILED"), eq(123L), any(),
                contains("ACCOUNT_LINK_REQUIRED"));
    }

    /**
     * #463: the legacy one-arg {@link AccountLinkRequiredException} constructor
     * (no email hint) still works — the facade falls back to {@code emailHintForLockout}
     * which is null for OAuth flows. The audit row fires but entityId is null.
     * This backward-compat test guards against breaking existing callers that
     * haven't been updated to pass the email.
     */
    @Test
    @DisplayName("#463 — legacy one-arg AccountLinkRequiredException still audits AUTH_FAILED (entityId null for OAuth)")
    void oauthLinkRequired_legacyCtor_preservesBackwardCompatibility() {
        // Legacy ctor: no targetEmail — fallback is emailHintForLockout (null for OAuth)
        when(authenticationManager.authenticate(any()))
                .thenThrow(new AccountLinkRequiredException(
                        "Existing password account; explicit link required"));

        AuthResult result = facade.authenticate(
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.ACCOUNT_LINK_REQUIRED, failed.reason());
        assertEquals("auth.oauth.link-required", failed.userMessageKey());

        // Audit fires; entityId is null because neither targetEmail nor emailHintForLockout
        // is available on the OAuth path.
        verify(auditService).logAction(
                eq("USER"), isNull(), eq("AUTH_FAILED"), isNull(), any(),
                contains("ACCOUNT_LINK_REQUIRED"));
    }

    /**
     * #463: an OAuth rejection with a reason OTHER than {@code ACCOUNT_LINK_REQUIRED}
     * (e.g., {@code BadCredentialsException} wrapping an {@code INVALID_PROVIDER_TOKEN}
     * scenario) must NOT go through the targetEmail enrichment path — the standard
     * {@code emailHintForLockout} fallback (null for OAuth) applies, so the audit
     * row still fires but via the generic bad-credentials branch, not the link path.
     */
    @Test
    @DisplayName("#463 — non-ACCOUNT_LINK_REQUIRED OAuth rejection does not use targetEmail path; audit still fires")
    void nonLinkOAuthRejection_unaffectedByEnrichment() {
        // BadCredentialsException — not AccountLinkRequiredException — so the
        // ACCOUNT_LINK_REQUIRED / targetEmail branch is never entered.
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("invalid google id token"));

        AuthResult result = facade.authenticate(
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());

        // Audit fires via the bad-credentials branch — entityId null (no email hint on OAuth).
        // The critical assertion: accountLinkRequired enrichment path was NOT used
        // (reason is INVALID_CREDENTIALS, not ACCOUNT_LINK_REQUIRED).
        verify(auditService).logAction(
                eq("USER"), isNull(), eq("AUTH_FAILED"), isNull(), any(),
                contains("INVALID_CREDENTIALS"));
    }

    // ─── linkOAuth — Apple and Google (#574) ───────────────────────────────

    /**
     * Helper — build a minimal valid token payload for provider linking tests.
     */
    private ObjectNode tokenPayload(String email, String sub) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("email", email);
        node.put("sub", sub);
        node.put("email_verified", true);
        return node;
    }

    @Test
    @DisplayName("#574 — Apple link happy path: persists APPLE provider/sub, returns OAUTH_APPLE method")
    void appleLinkHappyPath() {
        User currentUser = User.builder().id(2L).email("foo@x.com")
                .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();

        when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                .thenReturn(tokenPayload("foo@x.com", "apple-sub-1"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-1"))
                .thenReturn(Optional.empty());

        AuthResult result = facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, "Josh", "O");

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals(AuthMethod.OAUTH_APPLE, a.method());
        assertEquals(AuthProvider.APPLE, currentUser.getAuthProvider());
        assertEquals("apple-sub-1", currentUser.getProviderId());
        verify(userRepository).save(currentUser);
    }

    @Test
    @DisplayName("#574 — Apple link email mismatch returns OAUTH_LINK_EMAIL_MISMATCH")
    void appleLinkEmailMismatch() {
        User currentUser = User.builder().id(2L).email("foo@x.com")
                .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();

        when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                .thenReturn(tokenPayload("bar@x.com", "apple-sub-1"));

        AuthResult result = facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.OAUTH_LINK_EMAIL_MISMATCH, failed.reason());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("#574 — Apple link sub conflict returns OAUTH_LINK_SUBJECT_CONFLICT")
    void appleLinkSubjectConflict() {
        User currentUser = User.builder().id(2L).email("foo@x.com")
                .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();
        User otherUser = User.builder().id(99L).email("foo@x.com").build();

        when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                .thenReturn(tokenPayload("foo@x.com", "apple-sub-1"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-1"))
                .thenReturn(Optional.of(otherUser));

        AuthResult result = facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.OAUTH_LINK_SUBJECT_CONFLICT, failed.reason());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("#574 — Apple re-link same sub is idempotent (success, no write)")
    void appleLinkIdempotent() {
        User currentUser = User.builder().id(2L).email("foo@x.com")
                .authProvider(AuthProvider.APPLE).providerId("apple-sub-1")
                .role(UserRole.PLAYER).isActive(true).build();

        when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                .thenReturn(tokenPayload("foo@x.com", "apple-sub-1"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-1"))
                .thenReturn(Optional.of(currentUser));

        AuthResult result = facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, null, null);

        assertInstanceOf(AuthResult.Authenticated.class, result);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("#574 — Google link still works with new List<OAuthTokenVerifier> injection (regression)")
    void googleLinkRegression() {
        User currentUser = User.builder().id(3L).email("g@x.com")
                .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();

        when(googleVerifier.verify(OAuthProvider.GOOGLE, "g-id-token"))
                .thenReturn(tokenPayload("g@x.com", "google-sub-1"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "google-sub-1"))
                .thenReturn(Optional.empty());

        AuthResult result = facade.linkOAuth(currentUser, "g-id-token", OAuthProvider.GOOGLE, null, null);

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals(AuthMethod.OAUTH_GOOGLE, a.method());
        assertEquals(AuthProvider.GOOGLE, currentUser.getAuthProvider());
        assertEquals("google-sub-1", currentUser.getProviderId());
        verify(googleVerifier).verify(OAuthProvider.GOOGLE, "g-id-token");
        verify(appleVerifier, never()).verify(any(), anyString());
        verify(userRepository).save(currentUser);
    }
}
