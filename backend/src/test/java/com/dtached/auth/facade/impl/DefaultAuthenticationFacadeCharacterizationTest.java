package com.dtached.auth.application.facade.impl;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
import com.dtached.notification.port.NotificationPort;
import com.dtached.shared.domain.enums.UserRole;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Duration;
import java.time.Instant;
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
 * Characterization tests for {@link DefaultAuthenticationFacade} — W0 safety net
 * ahead of W5 (auth facade split). See issue #673 / #656.
 *
 * <p>These tests pin the <em>current observable behaviour</em> of the facade so
 * any decomposition PR that silently drops an audit call, shifts side-effect
 * ordering, or changes a mapped result will break a test immediately.
 *
 * <p>Focus areas — gaps that
 * {@link DefaultAuthenticationFacadeTest} and {@link LinkOAuthFacadeTest} do
 * not already cover:
 *
 * <ul>
 *   <li>Generic {@link AuthenticationException} fall-through branch (not
 *       caught as a more-specific subclass).</li>
 *   <li>Principal-type misregistration (provider returns non-{@code User} principal)
 *       maps to AUTH_METHOD_UNAVAILABLE, not a thrown exception.</li>
 *   <li>Refresh-token replay handler when the token has a null user.</li>
 *   <li>Refresh-token replay handler when notification port throws — audit still
 *       fires, user-visible result unchanged.</li>
 *   <li>Refresh with a null (not just blank-string) token.</li>
 *   <li>Password failure where the email hint does NOT resolve to a user —
 *       entityId stays null on the audit row.</li>
 *   <li>OAuth (Apple) <em>authentication</em> success — previously only Google
 *       authentication + Apple link were pinned.</li>
 *   <li>{@code buildSnapshot} is called with the method name — verifies the
 *       snapshot payload shape that audit dashboards key on.</li>
 *   <li>{@code linkOAuth} enrichment overwrites verifier names when the
 *       credential supplies a non-blank value (Apple one-time payload).</li>
 *   <li>{@code linkOAuth} enrichment does NOT overwrite when credential name
 *       fields are null/blank (repeat Apple sign-in preserves verifier names).</li>
 * </ul>
 */
class DefaultAuthenticationFacadeCharacterizationTest {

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

    // ───────────────────────── authenticate() catch-all branches ─────────────────────────

    /**
     * The facade has a generic {@link AuthenticationException} catch that runs
     * only when none of the more-specific handlers (LockedException,
     * DisabledException, AccountLinkRequiredException, TotpLockedOutException,
     * BadCredentialsException) match. This currently degrades to
     * INVALID_CREDENTIALS with an audit subReason of "auth-exception". Pinning
     * this branch prevents W5 from accidentally removing the fallback.
     */
    @Test
    @DisplayName("Generic AuthenticationException (non-subclass) maps to Failed(INVALID_CREDENTIALS) with 'auth-exception' subReason")
    void genericAuthenticationException_mapsToInvalidCredentialsWithAuthExceptionSubReason() {
        AuthenticationException generic = new AuthenticationException("unclassified") {};
        when(authenticationManager.authenticate(any())).thenThrow(generic);

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
        assertEquals("auth.invalid-credentials", failed.userMessageKey());
        // Snapshot must carry the 'auth-exception' subReason so operators can
        // distinguish this pathway from a vanilla bad-credentials rejection.
        verify(auditService).buildSnapshot(
                eq("reason"), eq("INVALID_CREDENTIALS"),
                eq("subReason"), eq("auth-exception"));
    }

    /**
     * Provider returned an authenticated token with a principal that is NOT a
     * {@link User}. This is a programming error (every provider must load the
     * concrete user entity before returning an authed token), but the facade
     * currently degrades gracefully to AUTH_METHOD_UNAVAILABLE rather than
     * throwing. Pinning preserves that tolerance.
     */
    @Test
    @DisplayName("Non-User principal (e.g. raw String) maps to Failed(AUTH_METHOD_UNAVAILABLE) — no exception thrown")
    void nonUserPrincipal_mapsToAuthMethodUnavailable() {
        PasswordAuthenticationToken withBadPrincipal = PasswordAuthenticationToken.authenticated(
                "not-a-user-object",
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(), AuthMethod.PASSWORD, false);
        when(authenticationManager.authenticate(any())).thenReturn(withBadPrincipal);

        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.AUTH_METHOD_UNAVAILABLE, failed.reason());
        assertEquals("auth.unavailable", failed.userMessageKey());
        verify(jwtEncoder, never()).issueAccessToken(any());
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    /**
     * Password BadCredentials with an email-hint that does NOT resolve to a
     * user — the audit row must still fire, but entityId is null. This is the
     * common "attacker probing unknown emails" case — we want it indexed the
     * same way as the known-email case but without a dangling FK.
     */
    @Test
    @DisplayName("Password failure with unknown email hint — AUTH_FAILED audit row has null entityId")
    void passwordFailureUnknownEmail_auditsWithNullEntityId() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("no such user"));

        facade.authenticate(new PasswordCredential("ghost@test.com", "pw", AuthContext.empty()));

        verify(auditService).logAction(
                eq("USER"), isNull(), eq("AUTH_FAILED"), isNull(), any(),
                contains("INVALID_CREDENTIALS"));
    }

    /**
     * Email-hint lookup normalises case + trims whitespace before hitting the
     * user repository. A frontend that passed " P@Test.com " must not cause a
     * missed lookup on the known lowercase entry. Pinning this keeps the
     * normalisation in the audit-lookup path.
     */
    @Test
    @DisplayName("Password failure audit lookup lower-cases and trims the email hint before findByEmail")
    void passwordFailureEmailHint_isNormalized() {
        when(userRepository.findByEmail("p@test.com")).thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("bad"));

        facade.authenticate(new PasswordCredential(" P@Test.com ", "pw", AuthContext.empty()));

        verify(userRepository).findByEmail("p@test.com");
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_FAILED"), eq(1L), any(),
                anyString());
    }

    /**
     * The auth snapshot uses buildSnapshot("method", <METHOD_NAME>) on success.
     * Dashboards/saved queries key off the snapshot payload, so pinning the
     * key/value pair shape guards against a split that accidentally renames or
     * reorders snapshot fields.
     */
    @Test
    @DisplayName("Password success builds snapshot with ('method', 'PASSWORD') key-value pair")
    void passwordSuccess_buildsSnapshotWithMethodKey() {
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(), AuthMethod.PASSWORD, false);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        verify(auditService).buildSnapshot("method", "PASSWORD");
    }

    /**
     * Apple <em>authentication</em> (not link) — previously only the Google
     * authenticate path was explicitly pinned. Confirms the Apple flow routes
     * to {@code OAUTH_APPLE} method and fires the audit snapshot under that
     * label.
     */
    @Test
    @DisplayName("OAuth Apple authentication success emits AUTH_SUCCESS with method=OAUTH_APPLE")
    void appleAuthenticateSuccess_auditsWithAppleMethod() {
        OAuthAuthenticationToken authed = OAuthAuthenticationToken.authenticated(
                user, OAuthProvider.APPLE, AuthContext.empty(), AuthMethod.OAUTH_APPLE,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        AuthResult result = facade.authenticate(
                new OAuthCredential(OAuthProvider.APPLE, "apple-id-token", null, null, AuthContext.empty()));

        var a = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals(AuthMethod.OAUTH_APPLE, a.method());
        verify(auditService).buildSnapshot("method", "OAUTH_APPLE");
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_SUCCESS"), eq(1L), any(),
                contains("OAUTH_APPLE"));
    }

    /**
     * TOTP step-up issues a pending-auth JWT with an expiresAt strictly in
     * the future (now + pending-auth TTL). Pinning this invariant keeps the
     * facade responsible for stamping the instant — a split that moves expiry
     * computation into a helper must not lose the "future-only" guarantee.
     */
    @Test
    @DisplayName("Password step-up (requires2fa) → TwoFactorRequired with expiresAt strictly in the future")
    void passwordStepUp_expiryIsInFuture() {
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(), AuthContext.empty(), AuthMethod.PASSWORD, true);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        Instant before = Instant.now();
        AuthResult result = facade.authenticate(
                new PasswordCredential("p@test.com", "pw", AuthContext.empty()));
        Instant after = Instant.now();

        var twoFactor = assertInstanceOf(AuthResult.TwoFactorRequired.class, result);
        assertTrue(twoFactor.expiresAt().isAfter(before),
                "expiresAt must be after test start");
        // TTL is 5 minutes per setUp(); allow a generous +1m tolerance
        assertTrue(twoFactor.expiresAt().isBefore(after.plus(Duration.ofMinutes(6))),
                "expiresAt must be within now + ttl + slack");
    }

    // ───────────────────────── refresh() edge cases ─────────────────────────

    /**
     * Refresh with a literal null string (not just blank). The facade's guard
     * is {@code refreshTokenStr == null || isBlank()} so a null must also
     * short-circuit to a Failed without touching the repository.
     */
    @Test
    @DisplayName("Refresh with null token → Failed without hitting repository")
    void refreshNullToken_failsWithoutRepoCall() {
        AuthResult result = facade.refresh(null, AuthContext.empty());

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_CREDENTIALS, failed.reason());
        assertEquals("auth.refresh.missing", failed.userMessageKey());
        verifyNoInteractions(refreshTokenRepository);
    }

    /**
     * Blank / empty token carries a DIFFERENT message key than an unknown
     * token. Pinning both prevents a split from flattening the two paths.
     */
    @Test
    @DisplayName("Refresh blank token message key is 'auth.refresh.missing' (not 'auth.refresh.invalid')")
    void refreshBlankToken_hasMissingMessageKey() {
        AuthResult result = facade.refresh("   ", AuthContext.empty());

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals("auth.refresh.missing", failed.userMessageKey());
    }

    /**
     * Unknown (repo returns empty) token maps to "auth.refresh.invalid" — a
     * different message key from the blank/missing path. Guards the
     * enumeration-oracle split that distinguishes "no token supplied" from
     * "token supplied but unknown".
     */
    @Test
    @DisplayName("Refresh unknown token message key is 'auth.refresh.invalid'")
    void refreshUnknownToken_hasInvalidMessageKey() {
        when(refreshTokenRepository.findByToken("nope")).thenReturn(Optional.empty());

        AuthResult result = facade.refresh("nope", AuthContext.empty());

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals("auth.refresh.invalid", failed.userMessageKey());
    }

    /**
     * Refresh-token replay where notificationPort.send throws — the user-
     * visible rejection and the audit row MUST still emit. This is critical
     * resilience behaviour because a flaky notification service must never
     * turn a replay into an apparent success.
     */
    @Test
    @DisplayName("Refresh replay tolerates notificationPort.send throwing — still returns Failed + audits")
    void refreshReplayToleratesNotificationError() {
        UUID familyId = UUID.randomUUID();
        RefreshToken alreadyRotated = RefreshToken.builder()
                .token("stolen")
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true)
                .build();
        when(refreshTokenRepository.findByToken("stolen")).thenReturn(Optional.of(alreadyRotated));
        when(refreshTokenRepository.revokeFamily(familyId)).thenReturn(1);
        doThrow(new RuntimeException("notification service down"))
                .when(notificationPort).send(any(), anyString(), anyString(), anyString(), any());

        AuthResult result = facade.refresh("stolen", AuthContext.empty());

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals("auth.refresh.replay-detected", failed.userMessageKey());
        // Audit must still have fired before the failing notification
        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("REFRESH_TOKEN_REPLAY_DETECTED"),
                eq(1L), any(), anyString());
    }

    /**
     * Refresh-token replay where the audit call itself throws — user-visible
     * rejection and notification still proceed. Audit failures must never
     * abort the security-critical response path.
     */
    @Test
    @DisplayName("Refresh replay tolerates auditService.logAction throwing — still returns Failed + notifies")
    void refreshReplayToleratesAuditError() {
        UUID familyId = UUID.randomUUID();
        RefreshToken alreadyRotated = RefreshToken.builder()
                .token("stolen")
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true)
                .build();
        when(refreshTokenRepository.findByToken("stolen")).thenReturn(Optional.of(alreadyRotated));
        when(refreshTokenRepository.revokeFamily(familyId)).thenReturn(1);
        doThrow(new RuntimeException("audit db down"))
                .when(auditService).logAction(any(), any(), eq("REFRESH_TOKEN_REPLAY_DETECTED"),
                        any(), any(), any());

        AuthResult result = facade.refresh("stolen", AuthContext.empty());

        assertInstanceOf(AuthResult.Failed.class, result);
        verify(notificationPort).send(
                eq(1L), eq("SECURITY_ALERT"), anyString(), anyString(), isNull());
    }

    /**
     * Refresh replay on a token whose user has already been deleted (user ==
     * null on the RefreshToken). The facade must still revoke the family but
     * must NOT attempt to notify (userId is null). Audit fires with null
     * entityId.
     */
    @Test
    @DisplayName("Refresh replay on orphaned token (user=null) — revokes family, audits with null userId, skips notify")
    void refreshReplay_orphanedToken_skipsNotify() {
        UUID familyId = UUID.randomUUID();
        RefreshToken orphan = RefreshToken.builder()
                .token("stolen")
                .user(null)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true)
                .build();
        when(refreshTokenRepository.findByToken("stolen")).thenReturn(Optional.of(orphan));
        when(refreshTokenRepository.revokeFamily(familyId)).thenReturn(3);

        AuthResult result = facade.refresh("stolen", AuthContext.empty());

        assertInstanceOf(AuthResult.Failed.class, result);
        verify(refreshTokenRepository).revokeFamily(familyId);
        verify(auditService).logAction(
                eq("USER"), isNull(), eq("REFRESH_TOKEN_REPLAY_DETECTED"),
                isNull(), any(), anyString());
        // No user to notify — notification port must be untouched
        verifyNoInteractions(notificationPort);
    }

    /**
     * Initial (non-rotation) issueRefreshToken mints a fresh family id for
     * the saved RefreshToken. Verified by capturing the save() argument on
     * the password happy path and asserting its familyId is not null.
     */
    @Test
    @DisplayName("Initial refresh-token issue generates a fresh non-null familyId")
    void initialRefreshTokenIssue_hasNonNullFamilyId() {
        PasswordAuthenticationToken authed = PasswordAuthenticationToken.authenticated(
                user, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(), AuthMethod.PASSWORD, false);
        when(authenticationManager.authenticate(any())).thenReturn(authed);

        facade.authenticate(new PasswordCredential("p@test.com", "pw", AuthContext.empty()));

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        assertNotNull(captor.getValue().getFamilyId(),
                "initial refresh token must carry a non-null familyId");
    }

    // ───────────────────────── linkOAuth payload enrichment (#574) ─────────────────────────

    @Nested
    @DisplayName("linkOAuth payload enrichment (Apple one-time name payload)")
    class LinkOAuthEnrichment {

        private ObjectNode payload(String email, String sub) {
            ObjectNode node = JsonNodeFactory.instance.objectNode();
            node.put("email", email);
            node.put("sub", sub);
            node.put("email_verified", true);
            return node;
        }

        /**
         * Apple Sign-In returns name fields only on the FIRST sign-in — subsequent
         * sign-ins lack given_name/family_name. The credential layer carries
         * the one-time payload forward so users aren't stranded nameless. This
         * test pins the enrichment write: a non-blank firstName/lastName MUST
         * land on the payload before downstream checks run.
         */
        @Test
        @DisplayName("Non-blank firstName/lastName overwrite payload's given_name/family_name")
        void nonBlankNames_overwritePayload() {
            User currentUser = User.builder().id(2L).email("foo@x.com")
                    .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();
            ObjectNode verifierPayload = payload("foo@x.com", "apple-sub-1");
            verifierPayload.put("given_name", "OldFirst");
            verifierPayload.put("family_name", "OldLast");
            when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                    .thenReturn(verifierPayload);
            when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-1"))
                    .thenReturn(Optional.empty());

            facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, "NewFirst", "NewLast");

            // After the mutating call, the verifier's payload reference must
            // reflect the overwrite (ObjectNode is mutable, shared by reference).
            assertEquals("NewFirst", verifierPayload.get("given_name").asText());
            assertEquals("NewLast", verifierPayload.get("family_name").asText());
        }

        /**
         * Null name arguments must NOT clobber the verifier-supplied names.
         * This is the "repeat Apple sign-in" case where the credential layer
         * has no new payload but the verifier may still have cached names
         * from an earlier call. Overwriting here would nuke the display name.
         */
        @Test
        @DisplayName("Null firstName/lastName do not overwrite verifier-supplied names")
        void nullNames_preserveVerifierPayload() {
            User currentUser = User.builder().id(2L).email("foo@x.com")
                    .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();
            ObjectNode verifierPayload = payload("foo@x.com", "apple-sub-2");
            verifierPayload.put("given_name", "VerifierFirst");
            verifierPayload.put("family_name", "VerifierLast");
            when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                    .thenReturn(verifierPayload);
            when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-2"))
                    .thenReturn(Optional.empty());

            facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, null, null);

            assertEquals("VerifierFirst", verifierPayload.get("given_name").asText());
            assertEquals("VerifierLast", verifierPayload.get("family_name").asText());
        }

        /**
         * Blank-string name arguments (whitespace-only) behave the same as
         * null — do not overwrite. Matches the facade's {@code isBlank()}
         * guard; pinning prevents a split from tightening to a pure
         * null-check.
         */
        @Test
        @DisplayName("Blank firstName/lastName do not overwrite verifier-supplied names")
        void blankNames_preserveVerifierPayload() {
            User currentUser = User.builder().id(2L).email("foo@x.com")
                    .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();
            ObjectNode verifierPayload = payload("foo@x.com", "apple-sub-3");
            verifierPayload.put("given_name", "VerifierFirst");
            verifierPayload.put("family_name", "VerifierLast");
            when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                    .thenReturn(verifierPayload);
            when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-3"))
                    .thenReturn(Optional.empty());

            facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, "   ", "\t");

            assertEquals("VerifierFirst", verifierPayload.get("given_name").asText());
            assertEquals("VerifierLast", verifierPayload.get("family_name").asText());
        }

        /**
         * When ONE name is supplied and the other is blank, only the supplied
         * one should overwrite. Pinning this avoids a split that treats the
         * pair atomically.
         */
        @Test
        @DisplayName("Only supplied name overwrites; the blank counterpart is ignored")
        void onlySuppliedNameOverwrites() {
            User currentUser = User.builder().id(2L).email("foo@x.com")
                    .authProvider(AuthProvider.LOCAL).role(UserRole.PLAYER).isActive(true).build();
            ObjectNode verifierPayload = payload("foo@x.com", "apple-sub-4");
            verifierPayload.put("given_name", "VerifierFirst");
            verifierPayload.put("family_name", "VerifierLast");
            when(appleVerifier.verify(OAuthProvider.APPLE, "apple-code"))
                    .thenReturn(verifierPayload);
            when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-4"))
                    .thenReturn(Optional.empty());

            facade.linkOAuth(currentUser, "apple-code", OAuthProvider.APPLE, "Override", "");

            assertEquals("Override", verifierPayload.get("given_name").asText());
            assertEquals("VerifierLast", verifierPayload.get("family_name").asText());
        }
    }

    // ───────────────────────── TOTP / WebAuthn supplementary ─────────────────────────

    /**
     * WebAuthn success audits with method=WEBAUTHN in the audit row BODY.
     * Pinning the human-readable body check (contains "WEBAUTHN") complements
     * the structured snapshot check already in DefaultAuthenticationFacadeTest.
     */
    @Test
    @DisplayName("WebAuthn success audit body contains 'WEBAUTHN' method name")
    void webauthnSuccess_auditBodyMentionsMethod() {
        WebAuthnAuthenticationToken authed = WebAuthnAuthenticationToken.authenticated(
                user, AuthContext.empty(), AuthMethod.WEBAUTHN,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        when(authenticationManager.authenticate(any(WebAuthnAuthenticationToken.class))).thenReturn(authed);

        facade.authenticate(new WebAuthnCredential("challenge-id", "{}", AuthContext.empty()));

        verify(auditService).logAction(
                eq("USER"), eq(1L), eq("AUTH_SUCCESS"), eq(1L), any(),
                contains("Login succeeded via WEBAUTHN"));
    }

    /**
     * TOTP rejection audit row subReason is "bad-credentials" — distinct from
     * the TOTP_LOCKED_OUT subReason ("totp-locked-out"). Pinning the subReason
     * string prevents a split from flattening the two to a common label.
     */
    @Test
    @DisplayName("TOTP BadCredentials rejection audit snapshot subReason is 'bad-credentials'")
    void totpBadCredentials_auditSubReasonIsBadCredentials() {
        when(authenticationManager.authenticate(any(TotpAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("wrong code"));

        facade.authenticate(new TotpStepUpCredential("pending-tok", "000000", AuthContext.empty()));

        verify(auditService).buildSnapshot(
                eq("reason"), eq("INVALID_CREDENTIALS"),
                eq("subReason"), eq("bad-credentials"));
    }
}
