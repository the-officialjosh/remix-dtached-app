package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AccountLinkRequiredException;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.validator.OAuthValidator;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuthAuthenticationProviderTest {

    @Mock private OAuthValidator validator;
    private OAuthAuthenticationProvider provider;
    private User user;

    @BeforeEach
    void setUp() {
        provider = new OAuthAuthenticationProvider(validator);
        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .role(UserRole.PLAYER)
                .isActive(true)
                .build();
    }

    @Test
    void supports_onlyOAuthAuthenticationToken() {
        assertTrue(provider.supports(OAuthAuthenticationToken.class));
        assertFalse(provider.supports(Authentication.class));
    }

    @Test
    @DisplayName("Verified outcome → authenticated token with User principal + ROLE_ authority")
    void verifiedReturnsAuthenticatedToken() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Verified(
                        user, AuthMethod.OAUTH_GOOGLE, false));

        OAuthAuthenticationToken input = OAuthAuthenticationToken.unauthenticated(
                OAuthProvider.GOOGLE, "id-token", AuthContext.empty());

        Authentication result = provider.authenticate(input);

        var authed = assertInstanceOf(OAuthAuthenticationToken.class, result);
        assertEquals(user, authed.getPrincipal());
        assertEquals(AuthMethod.OAUTH_GOOGLE, authed.getAuthMethod());
        assertEquals(1, authed.getAuthorities().size());
        assertTrue(authed.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_PLAYER")));
        assertTrue(authed.isAuthenticated());
    }

    @Test
    @DisplayName("Verified user without role → no authorities granted")
    void verifiedWithoutRoleHasNoAuthorities() {
        user.setRole(null);
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Verified(
                        user, AuthMethod.OAUTH_GOOGLE, false));

        OAuthAuthenticationToken input = OAuthAuthenticationToken.unauthenticated(
                OAuthProvider.GOOGLE, "id-token", AuthContext.empty());

        Authentication result = provider.authenticate(input);

        assertEquals(0, result.getAuthorities().size());
    }

    @Test
    @DisplayName("Rejected(INVALID_PROVIDER_TOKEN) → BadCredentialsException")
    void invalidProviderTokenThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.INVALID_PROVIDER_TOKEN));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(OAuthAuthenticationToken.unauthenticated(
                        OAuthProvider.GOOGLE, "bad-token", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(MALFORMED_REQUEST) → BadCredentialsException (missing/blank idToken)")
    void malformedRequestThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.MALFORMED_REQUEST));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(OAuthAuthenticationToken.unauthenticated(
                        OAuthProvider.GOOGLE, "", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(AUTH_METHOD_UNAVAILABLE) → BadCredentialsException")
    void authMethodUnavailableThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.AUTH_METHOD_UNAVAILABLE));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(OAuthAuthenticationToken.unauthenticated(
                        OAuthProvider.GOOGLE, "id-token", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(EMAIL_NOT_VERIFIED_BY_PROVIDER) → BadCredentialsException")
    void emailNotVerifiedThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(OAuthAuthenticationToken.unauthenticated(
                        OAuthProvider.GOOGLE, "id-token", AuthContext.empty())));
    }

    @Test
    @DisplayName("#214 — Rejected(ACCOUNT_LINK_REQUIRED) → AccountLinkRequiredException (not BadCredentials)")
    void accountLinkRequiredThrowsDistinctException() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.ACCOUNT_LINK_REQUIRED));

        AccountLinkRequiredException thrown = assertThrows(
                AccountLinkRequiredException.class,
                () -> provider.authenticate(OAuthAuthenticationToken.unauthenticated(
                        OAuthProvider.GOOGLE, "id-token", AuthContext.empty())));
        assertNotNull(thrown.getMessage());
    }
}
