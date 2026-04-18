package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuthValidatorTest {

    @Mock private UserRepository userRepository;
    @Mock private OAuthTokenVerifier tokenVerifier;

    private OAuthValidator validator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        // The tokenVerifier mock declares support for GOOGLE so that OAuthValidator's
        // supports()-based routing reaches verify() for all existing Google-flavoured tests.
        // Lenient because a few tests (e.g. blank-token guard) never reach the verifier at all.
        lenient().when(tokenVerifier.supports(OAuthProvider.GOOGLE)).thenReturn(true);
        validator = new OAuthValidator(userRepository, List.of(tokenVerifier));
    }

    @Test
    void supports_returnsOAuthCredentialClass() {
        assertEquals(OAuthCredential.class, validator.supports());
    }

    @Test
    void validate_returnsMalformed_whenIdTokenBlank() {
        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
        verifyNoInteractions(tokenVerifier);
    }

    @Test
    void validate_returnsUnavailable_whenProviderMisconfigured() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "tok"))
                .thenThrow(new IllegalStateException("Google OAuth is not configured"));

        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.AUTH_METHOD_UNAVAILABLE, rejected.reason());
    }

    @Test
    void validate_returnsInvalidProviderToken_whenVerificationFails() {
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, "tok"))
                .thenThrow(new BadCredentialsException("Invalid Google token"));

        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PROVIDER_TOKEN, rejected.reason());
    }

    @Test
    void validate_returnsInvalidProviderToken_whenPayloadMissingEmailOrSub() throws Exception {
        var payload = objectMapper.readTree("{\"given_name\":\"X\"}");
        when(tokenVerifier.verify(any(), any())).thenReturn(payload);

        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_PROVIDER_TOKEN, rejected.reason());
    }

    @Test
    void validate_returnsEmailNotVerified_whenProviderSaysUnverified() throws Exception {
        var payload = objectMapper.readTree(
                "{\"email\":\"a@g.com\",\"sub\":\"sub1\",\"email_verified\":false}");
        when(tokenVerifier.verify(any(), any())).thenReturn(payload);

        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER, rejected.reason());
    }

    @Test
    void validate_returnsVerified_forExistingLinkedAccount() throws Exception {
        var payload = objectMapper.readTree(
                "{\"email\":\"a@g.com\",\"sub\":\"sub1\",\"email_verified\":true,\"given_name\":\"A\"}");
        when(tokenVerifier.verify(any(), any())).thenReturn(payload);
        User existing = User.builder().id(10L).email("a@g.com").authProvider(AuthProvider.GOOGLE).providerId("sub1").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "sub1"))
                .thenReturn(Optional.of(existing));

        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.OAUTH_GOOGLE, verified.method());
        assertEquals(existing, verified.user());
        assertFalse(verified.requiresSecondFactor()); // OAuth never requires a second factor
    }

    @Test
    void validate_rejectsLinkRequired_whenEmailMatchesExistingLocalAccountWithNoProvider() throws Exception {
        // #214: a Google login that matches an existing local/password account's
        // email must NOT silently link. The user must explicitly link from
        // account settings — any silent link is account takeover.
        var payload = objectMapper.readTree(
                "{\"email\":\"a@g.com\",\"sub\":\"sub1\",\"email_verified\":true}");
        when(tokenVerifier.verify(any(), any())).thenReturn(payload);
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "sub1"))
                .thenReturn(Optional.empty());
        User local = User.builder().id(20L).email("a@g.com").authProvider(AuthProvider.LOCAL).build();
        when(userRepository.findByEmail("a@g.com")).thenReturn(Optional.of(local));

        var outcome = validator.validate(
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_LINK_REQUIRED, rejected.reason());
        verify(userRepository, never()).save(any(User.class));
        assertEquals(AuthProvider.LOCAL, local.getAuthProvider(),
                "fail-closed path must not mutate the local account's provider fields");
        assertNull(local.getProviderId(),
                "fail-closed path must not mutate the local account's providerId");
    }

    @Test
    void validate_createsNewUser_whenNoMatch() throws Exception {
        var payload = objectMapper.readTree(
                "{\"email\":\"n@g.com\",\"sub\":\"new-sub\",\"email_verified\":true,\"given_name\":\"N\",\"family_name\":\"U\"}");
        when(tokenVerifier.verify(any(), any())).thenReturn(payload);
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "new-sub")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("n@g.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(99L);
            return u;
        });

        var outcome = validator.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(99L, verified.user().getId());
        assertEquals("n@g.com", verified.user().getEmail());
        assertEquals(AuthProvider.GOOGLE, verified.user().getAuthProvider());
        assertTrue(Boolean.TRUE.equals(verified.user().getEmailConfirmed()));
    }

    // ── supports()-based dispatch tests ──────────────────────────────────────────

    @Test
    void dispatch_routesGoogleCredentialToGoogleVerifier() throws Exception {
        OAuthTokenVerifier googleVerifier = mock(OAuthTokenVerifier.class);
        OAuthTokenVerifier appleVerifier  = mock(OAuthTokenVerifier.class);
        when(googleVerifier.supports(OAuthProvider.GOOGLE)).thenReturn(true);
        // googleVerifier is found first for GOOGLE — appleVerifier.supports() is never consulted

        var payload = objectMapper.readTree(
                "{\"email\":\"g@g.com\",\"sub\":\"gsub\",\"email_verified\":true}");
        when(googleVerifier.verify(OAuthProvider.GOOGLE, "tok")).thenReturn(payload);

        User existing = User.builder().id(1L).email("g@g.com").authProvider(AuthProvider.GOOGLE).providerId("gsub").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "gsub"))
                .thenReturn(Optional.of(existing));

        OAuthValidator v = new OAuthValidator(userRepository, List.of(googleVerifier, appleVerifier));
        v.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        verify(googleVerifier).verify(OAuthProvider.GOOGLE, "tok");
        verify(appleVerifier, never()).verify(any(), any());
    }

    @Test
    void dispatch_routesAppleCredentialToAppleVerifier() throws Exception {
        OAuthTokenVerifier googleVerifier = mock(OAuthTokenVerifier.class);
        OAuthTokenVerifier appleVerifier  = mock(OAuthTokenVerifier.class);
        // googleVerifier returns false for APPLE → stream continues to appleVerifier
        when(googleVerifier.supports(OAuthProvider.APPLE)).thenReturn(false);
        when(appleVerifier.supports(OAuthProvider.APPLE)).thenReturn(true);

        var payload = objectMapper.readTree(
                "{\"email\":\"a@apple.com\",\"sub\":\"asub\",\"email_verified\":true}");
        when(appleVerifier.verify(OAuthProvider.APPLE, "code")).thenReturn(payload);

        User existing = User.builder().id(2L).email("a@apple.com").authProvider(AuthProvider.APPLE).providerId("asub").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "asub"))
                .thenReturn(Optional.of(existing));

        OAuthValidator v = new OAuthValidator(userRepository, List.of(googleVerifier, appleVerifier));
        v.validate(new OAuthCredential(OAuthProvider.APPLE, "code", null, null, AuthContext.empty()));

        verify(appleVerifier).verify(OAuthProvider.APPLE, "code");
        verify(googleVerifier, never()).verify(any(), any());
    }

    @Test
    void dispatch_throwsIllegalState_whenNoVerifierSupportsProvider() {
        OAuthTokenVerifier googleVerifier = mock(OAuthTokenVerifier.class);
        when(googleVerifier.supports(any())).thenReturn(false);

        OAuthValidator v = new OAuthValidator(userRepository, List.of(googleVerifier));
        // GOOGLE is unsupported → dispatch throws → mapped to AUTH_METHOD_UNAVAILABLE
        var outcome = v.validate(new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.AUTH_METHOD_UNAVAILABLE, rejected.reason());
    }

    // ── Apple-specific tests ─────────────────────────────────────────────────────

    /**
     * D1: Apple credential → outcome carries AuthMethod.OAUTH_APPLE.
     */
    @Test
    void apple_returnsVerifiedWithOAuthAppleMethod_forExistingLinkedAccount() {
        OAuthTokenVerifier appleVerifier = mock(OAuthTokenVerifier.class);
        when(appleVerifier.supports(OAuthProvider.APPLE)).thenReturn(true);

        ObjectNode payload = JsonNodeFactory.instance.objectNode();
        payload.put("email", "josh@apple.com");
        payload.put("sub", "apple-sub-1");
        payload.put("email_verified", true);
        payload.putNull("given_name");
        payload.putNull("family_name");
        when(appleVerifier.verify(OAuthProvider.APPLE, "auth-code")).thenReturn(payload);

        User existing = User.builder().id(5L).email("josh@apple.com")
                .authProvider(AuthProvider.APPLE).providerId("apple-sub-1").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-1"))
                .thenReturn(Optional.of(existing));

        OAuthValidator v = new OAuthValidator(userRepository, List.of(appleVerifier));
        var outcome = v.validate(new OAuthCredential(OAuthProvider.APPLE, "auth-code",
                "Josh", "O", AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.OAUTH_APPLE, verified.method());
        assertEquals(existing, verified.user());
    }

    /**
     * D2: First Apple sign-in — names from credential flow through to findOrCreate
     * (verified via the User built by save()).
     */
    @Test
    void apple_nameEnrichment_passesNamesToFindOrCreate_onFirstSignIn() {
        OAuthTokenVerifier appleVerifier = mock(OAuthTokenVerifier.class);
        when(appleVerifier.supports(OAuthProvider.APPLE)).thenReturn(true);

        // Verifier returns null names — names come from the credential, not the token.
        ObjectNode payload = JsonNodeFactory.instance.objectNode();
        payload.put("email", "josh@apple.com");
        payload.put("sub", "apple-sub-2");
        payload.put("email_verified", true);
        payload.putNull("given_name");
        payload.putNull("family_name");
        when(appleVerifier.verify(OAuthProvider.APPLE, "auth-code")).thenReturn(payload);

        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-2"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmail("josh@apple.com")).thenReturn(Optional.empty());

        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        when(userRepository.save(savedUser.capture())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });

        OAuthValidator v = new OAuthValidator(userRepository, List.of(appleVerifier));
        v.validate(new OAuthCredential(OAuthProvider.APPLE, "auth-code",
                "Josh", "O", AuthContext.empty()));

        User created = savedUser.getValue();
        assertEquals("Josh", created.getFirstName(),
                "given_name from credential must reach the new user's firstName");
        assertEquals("O", created.getLastName(),
                "family_name from credential must reach the new user's lastName");
    }

    /**
     * D3: Repeat Apple sign-in with null names — enrichment must NOT overwrite
     * the verifier's existing null/absent name fields in the JsonNode.
     */
    @Test
    void apple_nameEnrichment_doesNotOverwrite_whenCredentialNamesNull() {
        OAuthTokenVerifier appleVerifier = mock(OAuthTokenVerifier.class);
        when(appleVerifier.supports(OAuthProvider.APPLE)).thenReturn(true);

        // Simulate a repeat Apple sign-in: verifier returns null names.
        ObjectNode payload = JsonNodeFactory.instance.objectNode();
        payload.put("email", "josh@apple.com");
        payload.put("sub", "apple-sub-3");
        payload.put("email_verified", true);
        payload.putNull("given_name");
        payload.putNull("family_name");
        when(appleVerifier.verify(OAuthProvider.APPLE, "auth-code")).thenReturn(payload);

        User existing = User.builder().id(7L).email("josh@apple.com")
                .authProvider(AuthProvider.APPLE).providerId("apple-sub-3")
                .firstName("Josh").lastName("O").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-3"))
                .thenReturn(Optional.of(existing));

        OAuthValidator v = new OAuthValidator(userRepository, List.of(appleVerifier));
        // Repeat sign-in: credential carries null names (Apple doesn't resend them).
        v.validate(new OAuthCredential(OAuthProvider.APPLE, "auth-code",
                null, null, AuthContext.empty()));

        // The payload JsonNode must not have been mutated with blank values.
        assertTrue(payload.get("given_name").isNull(),
                "given_name in the JsonNode must stay null when credential firstName is null");
        assertTrue(payload.get("family_name").isNull(),
                "family_name in the JsonNode must stay null when credential lastName is null");

        // The existing user's names must not have been overwritten.
        assertEquals("Josh", existing.getFirstName(), "existing user firstName must be unchanged");
        assertEquals("O", existing.getLastName(), "existing user lastName must be unchanged");
    }

    /**
     * D4: Email on an existing LOCAL user — Apple sign-in must be rejected with
     * ACCOUNT_LINK_REQUIRED (same as the Google path).
     */
    @Test
    void apple_rejectsLinkRequired_whenEmailMatchesExistingLocalAccount() {
        OAuthTokenVerifier appleVerifier = mock(OAuthTokenVerifier.class);
        when(appleVerifier.supports(OAuthProvider.APPLE)).thenReturn(true);

        ObjectNode payload = JsonNodeFactory.instance.objectNode();
        payload.put("email", "taken@local.com");
        payload.put("sub", "apple-sub-4");
        payload.put("email_verified", true);
        when(appleVerifier.verify(OAuthProvider.APPLE, "auth-code")).thenReturn(payload);

        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.APPLE, "apple-sub-4"))
                .thenReturn(Optional.empty());
        User local = User.builder().id(99L).email("taken@local.com").authProvider(AuthProvider.LOCAL).build();
        when(userRepository.findByEmail("taken@local.com")).thenReturn(Optional.of(local));

        OAuthValidator v = new OAuthValidator(userRepository, List.of(appleVerifier));
        var outcome = v.validate(new OAuthCredential(OAuthProvider.APPLE, "auth-code",
                "Josh", "O", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_LINK_REQUIRED, rejected.reason());
        verify(userRepository, never()).save(any(User.class));
    }

    /**
     * D5: GOOGLE credential regression — authMethodFor must still emit OAUTH_GOOGLE.
     */
    @Test
    void google_stillEmitsOAuthGoogleMethod() throws Exception {
        var payload = objectMapper.readTree(
                "{\"email\":\"g@g.com\",\"sub\":\"gsub\",\"email_verified\":true}");
        when(tokenVerifier.verify(any(), any())).thenReturn(payload);

        User existing = User.builder().id(3L).email("g@g.com")
                .authProvider(AuthProvider.GOOGLE).providerId("gsub").build();
        when(userRepository.findByAuthProviderAndProviderId(AuthProvider.GOOGLE, "gsub"))
                .thenReturn(Optional.of(existing));

        var outcome = validator.validate(
                new OAuthCredential(OAuthProvider.GOOGLE, "tok", null, null, AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.OAUTH_GOOGLE, verified.method(),
                "Google credential must still produce OAUTH_GOOGLE after authMethodFor refactor");
    }
}
