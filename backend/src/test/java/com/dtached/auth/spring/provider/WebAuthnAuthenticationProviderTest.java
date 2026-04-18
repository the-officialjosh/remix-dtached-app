package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.validator.WebAuthnValidator;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebAuthnAuthenticationProviderTest {

    @Mock private WebAuthnValidator validator;
    private WebAuthnAuthenticationProvider provider;
    private User user;

    @BeforeEach
    void setUp() {
        provider = new WebAuthnAuthenticationProvider(validator);
        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .role(UserRole.PLAYER)
                .isActive(true)
                .build();
    }

    @Test
    void supports_onlyWebAuthnAuthenticationToken() {
        assertTrue(provider.supports(WebAuthnAuthenticationToken.class));
        assertFalse(provider.supports(Authentication.class));
    }

    @Test
    @DisplayName("Verified outcome → authenticated token with WEBAUTHN method + ROLE_ authority")
    void verifiedReturnsAuthenticatedToken() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Verified(
                        user, AuthMethod.WEBAUTHN, false));

        WebAuthnAuthenticationToken input = WebAuthnAuthenticationToken.unauthenticated(
                "challenge-id", "{\"id\":\"cred\"}", AuthContext.empty());

        Authentication result = provider.authenticate(input);

        var authed = assertInstanceOf(WebAuthnAuthenticationToken.class, result);
        assertEquals(user, authed.getPrincipal());
        assertEquals(AuthMethod.WEBAUTHN, authed.getAuthMethod());
        assertTrue(authed.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_PLAYER")));
        assertTrue(authed.isAuthenticated());
    }

    @Test
    @DisplayName("Rejected(INVALID_ASSERTION) → BadCredentialsException")
    void invalidAssertionThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.INVALID_ASSERTION));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(WebAuthnAuthenticationToken.unauthenticated(
                        "challenge-id", "{}", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(MALFORMED_REQUEST) → BadCredentialsException")
    void malformedRequestThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.MALFORMED_REQUEST));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(WebAuthnAuthenticationToken.unauthenticated(
                        "", "", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(UNKNOWN_PRINCIPAL) → BadCredentialsException")
    void unknownPrincipalThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.UNKNOWN_PRINCIPAL));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(WebAuthnAuthenticationToken.unauthenticated(
                        "challenge-id", "{}", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(ACCOUNT_DEACTIVATED) → DisabledException")
    void accountDeactivatedThrowsDisabled() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.ACCOUNT_DEACTIVATED));

        assertThrows(DisabledException.class,
                () -> provider.authenticate(WebAuthnAuthenticationToken.unauthenticated(
                        "challenge-id", "{}", AuthContext.empty())));
    }
}
