package com.dtached.auth.spring;

import com.dtached.auth.application.facade.AccountLinkRequiredException;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.validator.OAuthValidator;
import com.dtached.auth.application.listener.LoginTrackingListener;
import com.dtached.auth.infrastructure.security.OAuthAuthenticationProvider;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.application.service.LoginTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.player.domain.entity.Player;

/**
 * End-to-end behavioural test that wires together the OAuth pieces of Spring
 * Security (without Boot context): ProviderManager → OAuthAuthenticationProvider
 * → OAuthValidator → LoginTrackingListener.
 *
 * <p>Verifies three acceptance-criteria paths from issue #411:
 * <ol>
 *   <li><b>ACCOUNT_LINK_REQUIRED</b>: when OAuthValidator returns a rejected
 *       outcome with {@code ACCOUNT_LINK_REQUIRED}, OAuthAuthenticationProvider
 *       must throw the specific {@link AccountLinkRequiredException} subclass
 *       (not a generic {@code BadCredentialsException}) so the facade can
 *       distinguish it from other failures (#214).</li>
 *   <li><b>Pre-linked account (happy path)</b>: valid token for a user that
 *       already exists under the provider → authenticated token, correct
 *       authorities, login tracked via the event listener.</li>
 *   <li><b>New user (brand-new OAuth sign-up)</b>: valid token for an email
 *       not yet in the system → authenticated token, {@code OAUTH_GOOGLE} method,
 *       login tracked.</li>
 * </ol>
 *
 * <p>Uses a manual {@code ApplicationEventPublisher} on ProviderManager so the
 * listeners fire; this keeps the test independent of Spring Boot's bean context
 * (which the project's integration tests avoid because the Flyway migrations use
 * PostgreSQL syntax and need Testcontainers to run).
 */
@ExtendWith(MockitoExtension.class)
class SpringSecurityOAuthIntegrationTest {

    @Mock private OAuthValidator oAuthValidator;
    @Mock private LoginTrackingService loginTrackingService;

    private OAuthAuthenticationProvider provider;
    private LoginTrackingListener trackingListener;
    private AuthenticationManager authenticationManager;

    @BeforeEach
    void setUp() {
        provider = new OAuthAuthenticationProvider(oAuthValidator);
        trackingListener = new LoginTrackingListener(loginTrackingService);

        ProviderManager pm = new ProviderManager(List.of(provider));
        pm.setEraseCredentialsAfterAuthentication(false);
        // Fire events through our listener set — mirrors Spring Boot wiring.
        pm.setAuthenticationEventPublisher(
                new org.springframework.security.authentication.DefaultAuthenticationEventPublisher(
                        event -> {
                            if (event instanceof AuthenticationSuccessEvent se) {
                                trackingListener.onAuthenticationSuccess(se);
                            }
                            // OAuth failures are BadCredentials or AccountLinkRequired —
                            // no lockout listener needed for the OAuth chain.
                        }));
        authenticationManager = pm;
    }

    private OAuthAuthenticationToken tokenFor(String idToken) {
        return OAuthAuthenticationToken.unauthenticated(OAuthProvider.GOOGLE, idToken, AuthContext.empty());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 1 — ACCOUNT_LINK_REQUIRED: throws specific exception, not generic bad-creds
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("ACCOUNT_LINK_REQUIRED: provider throws AccountLinkRequiredException, not BadCredentialsException")
    void accountLinkRequiredThrowsSpecificException() {
        when(oAuthValidator.validate(any(OAuthCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.ACCOUNT_LINK_REQUIRED));

        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> authenticationManager.authenticate(tokenFor("id-token-for-existing-email")));

        assertInstanceOf(AccountLinkRequiredException.class, ex,
                "OAuthAuthenticationProvider must throw AccountLinkRequiredException (not BadCredentialsException) "
                        + "so the facade can distinguish it from generic bad-credentials (#214). Got: "
                        + ex.getClass().getSimpleName());

        // Verify login tracking was NOT fired for a rejected attempt
        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 2 — Happy path: pre-linked account
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Pre-linked account: valid token → authenticated with correct role authority + login tracked")
    void preLinkedAccountHappyPath() {
        User existingUser = User.builder()
                .id(42L)
                .email("player@dtached.com")
                .authProvider(AuthProvider.GOOGLE)
                .providerId("google-sub-abc123")
                .firstName("Jane")
                .lastName("Doe")
                .role(UserRole.PLAYER)
                .isActive(true)
                .emailConfirmed(true)
                .tokenVersion(0)
                .build();

        when(oAuthValidator.validate(any(OAuthCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(existingUser, AuthMethod.OAUTH_GOOGLE, false));

        Authentication result = authenticationManager.authenticate(tokenFor("valid-id-token"));

        assertTrue(result.isAuthenticated(),
                "Successful OAuth for a pre-linked account must produce an authenticated token");
        assertInstanceOf(OAuthAuthenticationToken.class, result,
                "Provider must return an OAuthAuthenticationToken");
        assertSame(existingUser, result.getPrincipal(),
                "Authenticated principal must be the resolved User");

        // Authority from role
        boolean hasPlayerRole = result.getAuthorities().stream()
                .anyMatch(a -> "ROLE_PLAYER".equals(a.getAuthority()));
        assertTrue(hasPlayerRole,
                "Authenticated token must carry ROLE_PLAYER authority derived from user.getRole()");

        // LoginTrackingListener fires via ProviderManager's success event
        verify(loginTrackingService).trackFacadeLogin(
                same(existingUser),
                any(AuthContext.class),
                eq(AuthMethod.OAUTH_GOOGLE));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 3 — New user: brand-new OAuth sign-up
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("New user sign-up: OAuthValidator creates new user → authenticated with OAUTH_GOOGLE method + login tracked")
    void newUserOAuthSignUp() {
        // A freshly persisted user: no role yet (set after profile step in onboarding)
        User newUser = User.builder()
                .id(99L)
                .email("newplayer@gmail.com")
                .authProvider(AuthProvider.GOOGLE)
                .providerId("google-sub-new999")
                .firstName("New")
                .lastName("Player")
                .photoUrl("https://lh3.googleusercontent.com/photo.jpg")
                .role(null)      // no role until onboarding complete
                .isActive(true)
                .emailConfirmed(true)
                .tokenVersion(0)
                .build();

        when(oAuthValidator.validate(any(OAuthCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(newUser, AuthMethod.OAUTH_GOOGLE, false));

        Authentication result = authenticationManager.authenticate(tokenFor("brand-new-user-token"));

        assertTrue(result.isAuthenticated());

        OAuthAuthenticationToken oauthToken = assertInstanceOf(OAuthAuthenticationToken.class, result);
        assertSame(newUser, oauthToken.getPrincipal());
        assertEquals(AuthMethod.OAUTH_GOOGLE, oauthToken.getAuthMethod(),
                "AuthMethod must be OAUTH_GOOGLE for new Google sign-up");

        // No role assigned yet → authority list should be empty
        assertTrue(result.getAuthorities().isEmpty(),
                "New user with no role must not carry any granted authority");

        // Login tracking still fires for new user
        verify(loginTrackingService).trackFacadeLogin(
                same(newUser),
                any(AuthContext.class),
                eq(AuthMethod.OAUTH_GOOGLE));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 4 — Other rejection reasons map to BadCredentialsException (not link-required)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("INVALID_PROVIDER_TOKEN rejection → BadCredentialsException (not AccountLinkRequiredException)")
    void invalidTokenRejectionThrowsBadCredentials() {
        when(oAuthValidator.validate(any(OAuthCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.INVALID_PROVIDER_TOKEN));

        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> authenticationManager.authenticate(tokenFor("tampered-token")));

        assertInstanceOf(BadCredentialsException.class, ex,
                "INVALID_PROVIDER_TOKEN must map to BadCredentialsException, not AccountLinkRequiredException");

        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    @Test
    @DisplayName("EMAIL_NOT_VERIFIED_BY_PROVIDER rejection → BadCredentialsException")
    void unverifiedEmailRejectionThrowsBadCredentials() {
        when(oAuthValidator.validate(any(OAuthCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Rejected(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER));

        AuthenticationException ex = assertThrows(AuthenticationException.class,
                () -> authenticationManager.authenticate(tokenFor("unverified-email-token")));

        assertInstanceOf(BadCredentialsException.class, ex,
                "EMAIL_NOT_VERIFIED_BY_PROVIDER must map to BadCredentialsException");

        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Test 5 — OAuthProvider and AuthContext propagate into authenticated token
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("AuthContext is preserved in the authenticated OAuthAuthenticationToken")
    void authContextPreservedInAuthenticatedToken() {
        User user = User.builder()
                .id(7L)
                .email("ctx@test.com")
                .authProvider(AuthProvider.GOOGLE)
                .providerId("google-sub-ctx")
                .role(UserRole.COACH)
                .isActive(true)
                .emailConfirmed(true)
                .tokenVersion(0)
                .build();

        when(oAuthValidator.validate(any(OAuthCredential.class))).thenReturn(
                new CredentialValidator.ValidationOutcome.Verified(user, AuthMethod.OAUTH_GOOGLE, false));

        AuthContext ctx = new AuthContext("203.0.113.5", "Mozilla/5.0", "corr-xyz", "en-CA");
        OAuthAuthenticationToken input = OAuthAuthenticationToken.unauthenticated(
                OAuthProvider.GOOGLE, "some-id-token", ctx);

        Authentication result = authenticationManager.authenticate(input);

        OAuthAuthenticationToken oauthToken = assertInstanceOf(OAuthAuthenticationToken.class, result);
        assertEquals(OAuthProvider.GOOGLE, oauthToken.getProvider(),
                "Provider must propagate from unauthenticated to authenticated token");
        assertEquals(ctx, oauthToken.getAuthContext(),
                "AuthContext must propagate from input token to the authenticated result");
    }
}
