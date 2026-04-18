package com.dtached.auth.infrastructure.security;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.validator.PasswordValidator;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Spring Security adapter for {@link PasswordValidator}.
 *
 * <p>Flow:
 * <ol>
 *   <li>Lookup user by email; if {@code User.lockedUntil &gt; now}, throw
 *       {@link LockedException} BEFORE invoking the validator — no bcrypt
 *       work on locked accounts. (Lockout COUNTERS live in the
 *       {@link com.dtached.auth.application.listener.LockoutEventListener} path —
 *       this provider only enforces the gate.)</li>
 *   <li>Delegate to {@link PasswordValidator#validate(PasswordCredential)}.</li>
 *   <li>Map {@code Rejected} → {@link BadCredentialsException} /
 *       {@link DisabledException}. Map {@code Verified} → authenticated
 *       {@link PasswordAuthenticationToken} carrying the {@link User}
 *       principal, a {@code ROLE_<role>} authority, and the
 *       {@code requiresSecondFactor} hint for the facade's step-up branch.</li>
 * </ol>
 *
 * <p>Only handles {@link PasswordAuthenticationToken} — Phase 2/3 adds
 * sibling providers for OAuth / WebAuthn / TOTP.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordAuthenticationProvider implements AuthenticationProvider {

    private final PasswordValidator validator;
    private final UserRepository userRepository;

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        PasswordAuthenticationToken input = (PasswordAuthenticationToken) authentication;
        String email = normalise(String.valueOf(input.getPrincipal()));
        String password = String.valueOf(input.getCredentials());
        AuthContext context = input.getAuthContext() != null
                ? input.getAuthContext() : AuthContext.empty();

        // Lockout pre-check — bcrypt is expensive; locked account = skip it
        checkLockout(email);

        CredentialValidator.ValidationOutcome outcome = validator.validate(
                new PasswordCredential(email, password, context));

        if (outcome instanceof CredentialValidator.ValidationOutcome.Rejected rejected) {
            throw mapRejectionToSpringException(rejected);
        }

        CredentialValidator.ValidationOutcome.Verified verified =
                (CredentialValidator.ValidationOutcome.Verified) outcome;
        User user = verified.user();

        Collection<GrantedAuthority> authorities = user.getRole() == null
                ? Collections.emptyList()
                : List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));

        return PasswordAuthenticationToken.authenticated(
                user, authorities, context,
                verified.method(),
                verified.requiresSecondFactor());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return PasswordAuthenticationToken.class.equals(authentication);
    }

    private void checkLockout(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        Optional<User> maybeUser = userRepository.findByEmail(email);
        if (maybeUser.isEmpty()) {
            return; // defer to validator so we don't reveal existence
        }
        User user = maybeUser.get();
        LocalDateTime lockedUntil = user.getLockedUntil();
        if (lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now())) {
            log.warn("Login attempt rejected for locked account: {} (until={})",
                    email, lockedUntil);
            throw new LockedException("locked-until:" + lockedUntil);
        }
    }

    private AuthenticationException mapRejectionToSpringException(
            CredentialValidator.ValidationOutcome.Rejected rejected) {
        return switch (rejected.reason()) {
            case ACCOUNT_DEACTIVATED -> new DisabledException("Account is deactivated");
            case UNKNOWN_PRINCIPAL, INVALID_CREDENTIALS, MALFORMED_REQUEST ->
                    new BadCredentialsException("Invalid email or password");
            // Password branch does not produce the other Rejected reasons today,
            // but map them to BadCredentials defensively so nothing throws
            // IllegalStateException if validation logic evolves.
            default -> new BadCredentialsException("Invalid email or password");
        };
    }

    private static String normalise(String email) {
        return email == null ? null : email.toLowerCase(Locale.ROOT).trim();
    }
}
