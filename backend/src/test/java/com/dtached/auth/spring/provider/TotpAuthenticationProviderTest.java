package com.dtached.auth.spring.provider;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.validator.TotpValidator;
import com.dtached.auth.spring.token.TotpAuthenticationToken;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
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
class TotpAuthenticationProviderTest {

    @Mock private TotpValidator validator;
    private TotpAuthenticationProvider provider;
    private User user;

    @BeforeEach
    void setUp() {
        provider = new TotpAuthenticationProvider(validator);
        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .role(UserRole.PLAYER)
                .isActive(true)
                .build();
    }

    @Test
    void supports_onlyTotpAuthenticationToken() {
        assertTrue(provider.supports(TotpAuthenticationToken.class));
        assertFalse(provider.supports(Authentication.class));
    }

    @Test
    @DisplayName("Verified outcome → authenticated token with ROLE_ authority")
    void verifiedReturnsAuthenticatedToken() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Verified(
                        user, AuthMethod.TOTP, false));

        TotpAuthenticationToken input = TotpAuthenticationToken.unauthenticated(
                "pending-tok", "123456", AuthContext.empty());

        Authentication result = provider.authenticate(input);

        var authed = assertInstanceOf(TotpAuthenticationToken.class, result);
        assertEquals(user, authed.getPrincipal());
        assertEquals(AuthMethod.TOTP, authed.getAuthMethod());
        assertTrue(authed.isAuthenticated());
    }

    @Test
    @DisplayName("Rejected(INVALID_TOTP_CODE) → BadCredentialsException")
    void invalidCodeThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.INVALID_TOTP_CODE));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(TotpAuthenticationToken.unauthenticated(
                        "pending-tok", "000000", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(INVALID_PENDING_AUTH_TOKEN) → BadCredentialsException (not Disabled)")
    void invalidPendingAuthThrowsBadCredentials() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.INVALID_PENDING_AUTH_TOKEN));

        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(TotpAuthenticationToken.unauthenticated(
                        "pending-tok", "123456", AuthContext.empty())));
    }

    @Test
    @DisplayName("Rejected(ACCOUNT_DEACTIVATED) → DisabledException")
    void accountDeactivatedThrowsDisabled() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.ACCOUNT_DEACTIVATED));

        assertThrows(DisabledException.class,
                () -> provider.authenticate(TotpAuthenticationToken.unauthenticated(
                        "pending-tok", "123456", AuthContext.empty())));
    }
}
