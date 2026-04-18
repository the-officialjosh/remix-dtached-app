package com.dtached.auth.infrastructure.token;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import com.dtached.auth.domain.entity.User;

/**
 * Spring {@link org.springframework.security.core.Authentication} token carrying
 * a password credential pair plus the contextual metadata the facade threads
 * through to downstream concerns (login tracking, lockout emails, audit).
 *
 * <p>Extends {@link UsernamePasswordAuthenticationToken} so existing Spring
 * Security machinery (e.g. failed-credentials events) still recognises it.
 *
 * <p>Two factory methods mirror the Spring pattern:
 * <ul>
 *   <li>{@link #unauthenticated(String, String, AuthContext)} — produced by
 *       the facade before handing off to the {@code AuthenticationManager}.</li>
 *   <li>{@link #authenticated(Object, Collection, AuthContext, AuthMethod, boolean)}
 *       — produced by the {@code PasswordAuthenticationProvider} on success;
 *       carries the {@code User} principal plus step-up hint.</li>
 * </ul>
 */
public class PasswordAuthenticationToken extends UsernamePasswordAuthenticationToken
        implements FacadeAuthenticationToken {

    private final transient AuthContext authContext;
    private final transient AuthMethod authMethod;
    private final boolean requiresSecondFactor;

    private PasswordAuthenticationToken(Object principal,
                                        Object credentials,
                                        AuthContext authContext) {
        super(principal, credentials);
        this.authContext = authContext;
        this.authMethod = null;
        this.requiresSecondFactor = false;
    }

    private PasswordAuthenticationToken(Object principal,
                                        Object credentials,
                                        Collection<? extends GrantedAuthority> authorities,
                                        AuthContext authContext,
                                        AuthMethod authMethod,
                                        boolean requiresSecondFactor) {
        super(principal, credentials, authorities);
        this.authContext = authContext;
        this.authMethod = authMethod;
        this.requiresSecondFactor = requiresSecondFactor;
    }

    /**
     * Build an unauthenticated token — used as input to
     * {@link org.springframework.security.authentication.AuthenticationManager#authenticate}.
     */
    public static PasswordAuthenticationToken unauthenticated(String email,
                                                              String password,
                                                              AuthContext context) {
        return new PasswordAuthenticationToken(email, password, context);
    }

    /**
     * Build an authenticated token — used as the provider's return value.
     * Credentials are cleared to avoid leaking the plaintext password into logs.
     */
    public static PasswordAuthenticationToken authenticated(Object principal,
                                                            Collection<? extends GrantedAuthority> authorities,
                                                            AuthContext context,
                                                            AuthMethod method,
                                                            boolean requiresSecondFactor) {
        return new PasswordAuthenticationToken(
                principal, null, authorities, context, method, requiresSecondFactor);
    }

    public AuthContext getAuthContext() {
        return authContext;
    }

    public AuthMethod getAuthMethod() {
        return authMethod;
    }

    public boolean isRequiresSecondFactor() {
        return requiresSecondFactor;
    }
}
