package com.dtached.auth.application.facade.impl;

import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.NotificationPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DefaultAuthenticationFacade#linkOAuth(User, String, OAuthProvider, String, String)}.
 *
 * <p>Each case covers one cell of the behaviour matrix documented on
 * {@link com.dtached.auth.application.facade.AuthenticationFacade#linkOAuth}.
 *
 * <p>See issue #408 / #574.
 */
class LinkOAuthFacadeTest {

    private UserRepository userRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private DtachedJwtEncoder jwtEncoder;
    private AuditService auditService;
    private OAuthTokenVerifier tokenVerifier;

    private DefaultAuthenticationFacade facade;
    private User currentUser;

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        jwtEncoder = mock(DtachedJwtEncoder.class);
        auditService = mock(AuditService.class);
        tokenVerifier = mock(OAuthTokenVerifier.class);
        AuthenticationManager authManager = mock(AuthenticationManager.class);
        NotificationPort notificationPort = mock(NotificationPort.class);

        // The verifier supports all providers for simplicity in these Google-focused tests
        when(tokenVerifier.supports(any(OAuthProvider.class))).thenReturn(true);

        facade = new DefaultAuthenticationFacade(
                userRepository, refreshTokenRepository, authManager,
                jwtEncoder, auditService, List.of(tokenVerifier), notificationPort);

        currentUser = User.builder()
                .id(42L)
                .email("player@test.com")
                .role(UserRole.PLAYER)
                .authProvider(AuthProvider.LOCAL)
                .isActive(true)
                .tokenVersion(0)
                .build();

        when(jwtEncoder.issueAccessToken(any(User.class))).thenReturn("access-jwt");
        when(jwtEncoder.issueRefreshToken()).thenReturn("refresh-str");
        when(jwtEncoder.getAccessExpirationMs()).thenReturn(3_600_000L);
        when(jwtEncoder.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(jwtEncoder.getPendingAuthTtl()).thenReturn(Duration.ofMinutes(5));

        when(auditService.buildSnapshot(any())).thenReturn(new java.util.LinkedHashMap<>());
    }

    // ─── helper ───────────────────────────────────────────────────────────────

    private ObjectNode validPayload(String email, String sub) {
        ObjectNode node = mapper.createObjectNode();
        node.put("email", email);
        node.put("sub", sub);
        node.put("email_verified", true);
        node.put("given_name", "Test");
        node.put("family_name", "User");
        return node;
    }

    // ─── happy path ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("Happy path — link writes GOOGLE provider, audits OAUTH_LINKED, returns access token")
    void happyPath_linksProviderAndAudits() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "id-tok"))
                .thenReturn(validPayload("player@test.com", "google-sub-123"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "google-sub-123"))
                .thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResult result = facade.linkOAuth(currentUser, "id-tok", OAuthProvider.GOOGLE, null, null);

        var auth = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", auth.accessToken());

        // User was saved with GOOGLE provider + subject
        verify(userRepository).save(argThat(u ->
                u.getAuthProvider() == AuthProvider.GOOGLE
                        && "google-sub-123".equals(u.getProviderId())));

        // Audit row written
        verify(auditService).logAction(
                eq("USER"), eq(42L), eq("OAUTH_LINKED"), eq(42L), any(), anyString());

        // Refresh token persisted
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    // ─── token verifier called ────────────────────────────────────────────────

    @Test
    @DisplayName("Token verifier is called with GOOGLE provider and the supplied id token")
    void tokenVerifierIsCalled() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "my-id-token"))
                .thenReturn(validPayload("player@test.com", "sub-xyz"));
        when(userRepository.findByAuthProviderAndProviderId(any(), any())).thenReturn(Optional.empty());
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        facade.linkOAuth(currentUser, "my-id-token", OAuthProvider.GOOGLE, null, null);

        verify(tokenVerifier).verify(OAuthProvider.GOOGLE, "my-id-token");
    }

    // ─── email mismatch ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Email mismatch → Failed(OAUTH_LINK_EMAIL_MISMATCH)")
    void emailMismatch_returnsEmailMismatchFailure() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "id-tok"))
                .thenReturn(validPayload("different@gmail.com", "google-sub-123"));

        AuthResult result = facade.linkOAuth(currentUser, "id-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.OAUTH_LINK_EMAIL_MISMATCH, failed.reason());
        assertEquals("auth.oauth.link.email-mismatch", failed.userMessageKey());

        // No write, no audit
        verify(userRepository, never()).save(any());
        verify(auditService, never()).logAction(any(), any(), eq("OAUTH_LINKED"), any(), any(), any());
    }

    @Test
    @DisplayName("Email mismatch is case-insensitive — 'PLAYER@TEST.COM' vs 'player@test.com' must succeed")
    void emailMatch_caseInsensitive() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "id-tok"))
                .thenReturn(validPayload("PLAYER@TEST.COM", "google-sub-casetest"));
        when(userRepository.findByAuthProviderAndProviderId(any(), eq("google-sub-casetest")))
                .thenReturn(Optional.empty());
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AuthResult result = facade.linkOAuth(currentUser, "id-tok", OAuthProvider.GOOGLE, null, null);

        assertInstanceOf(AuthResult.Authenticated.class, result);
    }

    // ─── subject conflict ─────────────────────────────────────────────────────

    @Test
    @DisplayName("Subject already bound to a different user → Failed(OAUTH_LINK_SUBJECT_CONFLICT)")
    void subjectConflict_returnsFailed() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "id-tok"))
                .thenReturn(validPayload("player@test.com", "google-sub-taken"));

        User otherUser = User.builder().id(99L).email("other@test.com").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "google-sub-taken"))
                .thenReturn(Optional.of(otherUser));

        AuthResult result = facade.linkOAuth(currentUser, "id-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.OAUTH_LINK_SUBJECT_CONFLICT, failed.reason());
        assertEquals("auth.oauth.link.already-linked-elsewhere", failed.userMessageKey());

        verify(userRepository, never()).save(any());
    }

    // ─── idempotent: already linked to same user ──────────────────────────────

    @Test
    @DisplayName("Subject already linked to currentUser (idempotent) → Authenticated without a write")
    void alreadyLinkedSameUser_idempotentSuccess() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "id-tok"))
                .thenReturn(validPayload("player@test.com", "google-sub-same"));

        // existingOwner IS currentUser
        User linkedSelf = User.builder()
                .id(42L) // same id as currentUser
                .email("player@test.com")
                .authProvider(AuthProvider.GOOGLE)
                .providerId("google-sub-same")
                .build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "google-sub-same"))
                .thenReturn(Optional.of(linkedSelf));

        AuthResult result = facade.linkOAuth(currentUser, "id-tok", OAuthProvider.GOOGLE, null, null);

        var auth = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", auth.accessToken());

        // No write (idempotent) and no OAUTH_LINKED audit row
        verify(userRepository, never()).save(any());
        verify(auditService, never()).logAction(any(), any(), eq("OAUTH_LINKED"), any(), any(), any());
    }

    // ─── email_verified check ─────────────────────────────────────────────────

    @Test
    @DisplayName("Payload with email_verified=false → Failed(EMAIL_NOT_VERIFIED_BY_PROVIDER)")
    void emailNotVerified_returnsEmailNotVerifiedFailure() {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("email", "player@test.com");
        payload.put("sub", "google-sub-unverified");
        payload.put("email_verified", false);
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "unverified-tok")).thenReturn(payload);

        AuthResult result = facade.linkOAuth(currentUser, "unverified-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER, failed.reason());

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Payload missing email_verified field → Failed(EMAIL_NOT_VERIFIED_BY_PROVIDER)")
    void missingEmailVerifiedField_returnsEmailNotVerifiedFailure() {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("email", "player@test.com");
        payload.put("sub", "google-sub-noverified");
        // email_verified intentionally absent
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "noverified-tok")).thenReturn(payload);

        AuthResult result = facade.linkOAuth(currentUser, "noverified-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER, failed.reason());
    }

    // ─── missing payload fields ───────────────────────────────────────────────

    @Test
    @DisplayName("Payload missing email field → Failed(INVALID_PROVIDER_TOKEN)")
    void missingEmailField_returnsInvalidProviderToken() {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("sub", "google-sub-noemail");
        payload.put("email_verified", true);
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "noemail-tok")).thenReturn(payload);

        AuthResult result = facade.linkOAuth(currentUser, "noemail-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_PROVIDER_TOKEN, failed.reason());
    }

    @Test
    @DisplayName("Payload missing sub field → Failed(INVALID_PROVIDER_TOKEN)")
    void missingSubField_returnsInvalidProviderToken() {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("email", "player@test.com");
        payload.put("email_verified", true);
        // sub intentionally absent
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "nosub-tok")).thenReturn(payload);

        AuthResult result = facade.linkOAuth(currentUser, "nosub-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_PROVIDER_TOKEN, failed.reason());
    }

    // ─── invalid token ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Token verifier throws BadCredentialsException → Failed(INVALID_PROVIDER_TOKEN)")
    void invalidToken_returnsFailed() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "bad-tok"))
                .thenThrow(new BadCredentialsException("invalid"));

        AuthResult result = facade.linkOAuth(currentUser, "bad-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.INVALID_PROVIDER_TOKEN, failed.reason());
    }

    @Test
    @DisplayName("Token verifier throws IllegalStateException (misconfigured) → Failed(AUTH_METHOD_UNAVAILABLE)")
    void verifierUnavailable_returnsFailed() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "any-tok"))
                .thenThrow(new IllegalStateException("Google client id not configured"));

        AuthResult result = facade.linkOAuth(currentUser, "any-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.AUTH_METHOD_UNAVAILABLE, failed.reason());
    }

    // ─── cross-provider guard (#574 T7) ──────────────────────────────────────

    @Test
    @DisplayName("User has GOOGLE linked → tries to link APPLE → Failed(OAUTH_LINK_ANOTHER_PROVIDER_BOUND)")
    void googleLinked_tryLinkApple_returnsAnotherProviderBound() {
        // Arrange: currentUser already has GOOGLE linked
        currentUser.setAuthProvider(AuthProvider.GOOGLE);
        currentUser.setProviderId("google-sub-existing");

        when(tokenVerifier.verify(OAuthProvider.APPLE, "apple-id-tok"))
                .thenReturn(validPayload("player@test.com", "apple-sub-123"));

        AuthResult result = facade.linkOAuth(currentUser, "apple-id-tok", OAuthProvider.APPLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND, failed.reason());

        // No save must occur
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("User has APPLE linked → tries to link GOOGLE → Failed(OAUTH_LINK_ANOTHER_PROVIDER_BOUND)")
    void appleLinked_tryLinkGoogle_returnsAnotherProviderBound() {
        // Arrange: currentUser already has APPLE linked
        currentUser.setAuthProvider(AuthProvider.APPLE);
        currentUser.setProviderId("apple-sub-existing");

        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "google-id-tok"))
                .thenReturn(validPayload("player@test.com", "google-sub-123"));

        AuthResult result = facade.linkOAuth(currentUser, "google-id-tok", OAuthProvider.GOOGLE, null, null);

        var failed = assertInstanceOf(AuthResult.Failed.class, result);
        assertEquals(AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND, failed.reason());

        // No save must occur
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("User has APPLE linked → re-links APPLE (idempotent) → Authenticated without a write (regression T6)")
    void appleLinked_reLinkApple_idempotentSuccess() {
        // Arrange: currentUser already has APPLE linked (same provider, same sub)
        currentUser.setAuthProvider(AuthProvider.APPLE);
        currentUser.setProviderId("apple-sub-same");

        when(tokenVerifier.verify(OAuthProvider.APPLE, "apple-id-tok"))
                .thenReturn(validPayload("player@test.com", "apple-sub-same"));

        // existingOwner IS currentUser
        User linkedSelf = User.builder()
                .id(42L)
                .email("player@test.com")
                .authProvider(AuthProvider.APPLE)
                .providerId("apple-sub-same")
                .build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-same"))
                .thenReturn(Optional.of(linkedSelf));

        AuthResult result = facade.linkOAuth(currentUser, "apple-id-tok", OAuthProvider.APPLE, null, null);

        var auth = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", auth.accessToken());

        // No write (idempotent) and no OAUTH_LINKED audit row
        verify(userRepository, never()).save(any());
        verify(auditService, never()).logAction(any(), any(), eq("OAUTH_LINKED"), any(), any(), any());
    }

    @Test
    @DisplayName("Password-only user (authProvider=LOCAL) → links APPLE → succeeds (happy-path T6 regression)")
    void localUser_linkApple_succeeds() {
        // currentUser has LOCAL (the default from setUp) — no OAuth linked yet
        when(tokenVerifier.verify(OAuthProvider.APPLE, "apple-id-tok"))
                .thenReturn(validPayload("player@test.com", "apple-sub-new"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-new"))
                .thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResult result = facade.linkOAuth(currentUser, "apple-id-tok", OAuthProvider.APPLE, null, null);

        var auth = assertInstanceOf(AuthResult.Authenticated.class, result);
        assertEquals("access-jwt", auth.accessToken());

        // User saved with APPLE provider
        verify(userRepository).save(argThat(u ->
                u.getAuthProvider() == AuthProvider.APPLE
                        && "apple-sub-new".equals(u.getProviderId())));
    }

    // ─── audit failure tolerance ──────────────────────────────────────────────

    @Test
    @DisplayName("Audit exception must not abort the link — tokens are still issued")
    void auditException_doesNotAbortLink() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "id-tok"))
                .thenReturn(validPayload("player@test.com", "google-sub-audit-fail"));
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "google-sub-audit-fail"))
                .thenReturn(Optional.empty());
        when(userRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        doThrow(new RuntimeException("audit DB down"))
                .when(auditService).logAction(any(), any(), eq("OAUTH_LINKED"), any(), any(), any());

        AuthResult result = facade.linkOAuth(currentUser, "id-tok", OAuthProvider.GOOGLE, null, null);

        // Tokens issued despite audit failure
        assertInstanceOf(AuthResult.Authenticated.class, result);
    }
}
