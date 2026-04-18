package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.TotpLockedOutException;
import com.dtached.auth.application.facade.validator.TotpValidator;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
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

    /**
     * #357 — TOTP_LOCKED_OUT must map to a distinct
     * {@link TotpLockedOutException} subclass, not the plain
     * BadCredentialsException used for garden-variety bad codes. The facade
     * keys on the subclass to surface the dedicated {@code TOTP_LOCKED_OUT}
     * reason instead of the generic {@code INVALID_CREDENTIALS}.
     */
    @Test
    @DisplayName("#357 — Rejected(TOTP_LOCKED_OUT) → TotpLockedOutException (not plain BadCredentials)")
    void totpLockedOutThrowsDistinctSubclass() {
        when(validator.validate(any()))
                .thenReturn(new CredentialValidator.ValidationOutcome.Rejected(
                        AuthFailureReason.TOTP_LOCKED_OUT));

        assertThrows(TotpLockedOutException.class,
                () -> provider.authenticate(TotpAuthenticationToken.unauthenticated(
                        "pending-tok", "000000", AuthContext.empty())));
    }
}
