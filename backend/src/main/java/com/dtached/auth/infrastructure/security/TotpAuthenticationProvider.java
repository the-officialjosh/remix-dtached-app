package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.TotpLockedOutException;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.application.facade.validator.TotpValidator;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Spring Security adapter for {@link TotpValidator}.
 *
 * <p>The second factor in the password → TOTP step-up flow. The validator
 * decodes the pending-auth JWT (via the
 * {@code pendingAuthJwtDecoder} bean, which rejects tokens whose purpose
 * isn't {@code pending_auth}) and verifies the 6-digit code against the
 * user's encrypted TOTP secret.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TotpAuthenticationProvider implements AuthenticationProvider {

    private final TotpValidator validator;

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        TotpAuthenticationToken input = (TotpAuthenticationToken) authentication;
        String pendingAuthToken = input.getPendingAuthToken();
        String code = (String) input.getCredentials();
        AuthContext context = input.getAuthContext() != null
                ? input.getAuthContext() : AuthContext.empty();

        CredentialValidator.ValidationOutcome outcome = validator.validate(
                new TotpStepUpCredential(pendingAuthToken, code, context));

        if (outcome instanceof CredentialValidator.ValidationOutcome.Rejected rejected) {
            throw mapRejectionToSpringException(rejected);
        }

        CredentialValidator.ValidationOutcome.Verified verified =
                (CredentialValidator.ValidationOutcome.Verified) outcome;
        User user = verified.user();

        Collection<GrantedAuthority> authorities = user.getRole() == null
                ? Collections.emptyList()
                : List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        return TotpAuthenticationToken.authenticated(user, context, verified.method(), authorities);
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return TotpAuthenticationToken.class.equals(authentication);
    }

    private AuthenticationException mapRejectionToSpringException(
            CredentialValidator.ValidationOutcome.Rejected rejected) {
        return switch (rejected.reason()) {
            case ACCOUNT_DEACTIVATED -> new DisabledException("Account is deactivated");
            case INVALID_PENDING_AUTH_TOKEN, UNKNOWN_PRINCIPAL, MALFORMED_REQUEST ->
                    new BadCredentialsException("Invalid pending-auth token");
            case INVALID_TOTP_CODE ->
                    new BadCredentialsException("Invalid TOTP code");
            case TOTP_LOCKED_OUT ->
                    // Distinct subclass so DefaultAuthenticationFacade can
                    // surface AuthFailureReason.TOTP_LOCKED_OUT instead of
                    // the generic INVALID_CREDENTIALS mapping (#357).
                    new TotpLockedOutException(
                            "TOTP failure counter reached threshold; full re-login required");
            default -> new BadCredentialsException("Invalid TOTP challenge");
        };
    }
}
