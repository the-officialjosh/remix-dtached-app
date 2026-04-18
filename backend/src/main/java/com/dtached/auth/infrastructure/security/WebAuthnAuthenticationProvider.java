package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.application.facade.validator.WebAuthnValidator;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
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
 * Spring Security adapter for {@link WebAuthnValidator}.
 *
 * <p>Deliberately thin: the validator already delegates to Yubico's
 * {@code RelyingParty.finishAssertion(...)} for all cryptographic work
 * (signature verify, origin check, RP-ID hash, challenge match, sign-count
 * replay detection). This provider is just the Spring plumbing — wrap the
 * input, map outcomes, return the authenticated token.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebAuthnAuthenticationProvider implements AuthenticationProvider {

    private final WebAuthnValidator validator;

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        WebAuthnAuthenticationToken input = (WebAuthnAuthenticationToken) authentication;
        AuthContext context = input.getAuthContext() != null
                ? input.getAuthContext() : AuthContext.empty();

        CredentialValidator.ValidationOutcome outcome = validator.validate(
                new WebAuthnCredential(
                        input.getChallengeId(),
                        (String) input.getCredentials(),
                        context));

        if (outcome instanceof CredentialValidator.ValidationOutcome.Rejected rejected) {
            throw mapRejectionToSpringException(rejected);
        }

        CredentialValidator.ValidationOutcome.Verified verified =
                (CredentialValidator.ValidationOutcome.Verified) outcome;
        User user = verified.user();

        Collection<GrantedAuthority> authorities = user.getRole() == null
                ? Collections.emptyList()
                : List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        return WebAuthnAuthenticationToken.authenticated(user, context, verified.method(), authorities);
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return WebAuthnAuthenticationToken.class.equals(authentication);
    }

    private AuthenticationException mapRejectionToSpringException(
            CredentialValidator.ValidationOutcome.Rejected rejected) {
        // WebAuthnValidator emits: MALFORMED_REQUEST, INVALID_ASSERTION,
        // UNKNOWN_PRINCIPAL, ACCOUNT_DEACTIVATED.
        return switch (rejected.reason()) {
            case ACCOUNT_DEACTIVATED -> new DisabledException("Account is deactivated");
            case MALFORMED_REQUEST ->
                    new BadCredentialsException("Missing or malformed WebAuthn assertion");
            case UNKNOWN_PRINCIPAL, INVALID_ASSERTION ->
                    new BadCredentialsException("Invalid passkey assertion");
            default -> new BadCredentialsException("Invalid passkey assertion");
        };
    }
}
