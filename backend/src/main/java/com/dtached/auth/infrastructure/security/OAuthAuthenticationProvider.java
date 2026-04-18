package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AccountLinkRequiredException;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.validator.OAuthValidator;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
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
 * Spring Security adapter for {@link OAuthValidator}.
 *
 * <p>Wraps the existing validator bean so OAuth login flows through the
 * same {@code AuthenticationManager} pipeline as password auth. Events
 * ({@code AuthenticationSuccessEvent} / failure) fire automatically from
 * the {@code ProviderManager}, so {@code LoginTrackingListener} picks up
 * the success exactly the same way it does for password.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OAuthAuthenticationProvider implements AuthenticationProvider {

    private final OAuthValidator validator;

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        OAuthAuthenticationToken input = (OAuthAuthenticationToken) authentication;
        String idToken = (String) input.getCredentials();
        AuthContext context = input.getAuthContext() != null
                ? input.getAuthContext() : AuthContext.empty();

        CredentialValidator.ValidationOutcome outcome = validator.validate(
                new OAuthCredential(input.getProvider(), idToken, null, null, context));

        if (outcome instanceof CredentialValidator.ValidationOutcome.Rejected rejected) {
            throw mapRejectionToSpringException(rejected);
        }

        CredentialValidator.ValidationOutcome.Verified verified =
                (CredentialValidator.ValidationOutcome.Verified) outcome;
        User user = verified.user();

        Collection<GrantedAuthority> authorities = user.getRole() == null
                ? Collections.emptyList()
                : List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        return OAuthAuthenticationToken.authenticated(
                user, input.getProvider(), context, verified.method(), authorities);
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return OAuthAuthenticationToken.class.equals(authentication);
    }

    private AuthenticationException mapRejectionToSpringException(
            CredentialValidator.ValidationOutcome.Rejected rejected) {
        // OAuthValidator emits: MALFORMED_REQUEST, AUTH_METHOD_UNAVAILABLE,
        // INVALID_PROVIDER_TOKEN, EMAIL_NOT_VERIFIED_BY_PROVIDER, ACCOUNT_LINK_REQUIRED.
        // The default arm keeps us safe if a new reason is added later.
        return switch (rejected.reason()) {
            case MALFORMED_REQUEST ->
                    new BadCredentialsException("Missing or malformed provider token");
            case EMAIL_NOT_VERIFIED_BY_PROVIDER ->
                    new BadCredentialsException("Provider reports email not verified");
            case AUTH_METHOD_UNAVAILABLE ->
                    new BadCredentialsException("OAuth verification unavailable");
            // #410: pass targetEmail so the facade can resolve userId for the audit row.
            case ACCOUNT_LINK_REQUIRED ->
                    new AccountLinkRequiredException(
                            "Existing password account with this email; explicit link required",
                            rejected.targetEmail());
            default -> new BadCredentialsException("Invalid provider token");
        };
    }
}
