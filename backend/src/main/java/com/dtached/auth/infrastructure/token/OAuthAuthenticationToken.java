package com.dtached.auth.infrastructure.token;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.OAuthProvider;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import com.dtached.auth.domain.entity.User;

/**
 * Spring {@link org.springframework.security.core.Authentication} token
 * carrying an OAuth ID token from a specific provider (Google today).
 *
 * <p>Before authentication (produced by the facade):
 * {@code principal = provider}, {@code credentials = idToken}.
 *
 * <p>After authentication (produced by {@code OAuthAuthenticationProvider}):
 * {@code principal = User}, {@code credentials = null}, authorities derived
 * from the user's role, {@code authMethod} populated.
 */
public class OAuthAuthenticationToken extends AbstractAuthenticationToken
        implements FacadeAuthenticationToken {

    private final transient OAuthProvider provider;
    private final transient String idToken;
    private final transient AuthContext authContext;
    private final transient Object principal;
    private final transient AuthMethod authMethod;

    private OAuthAuthenticationToken(OAuthProvider provider,
                                     String idToken,
                                     AuthContext authContext) {
        super(java.util.List.of());
        this.provider = provider;
        this.idToken = idToken;
        this.authContext = authContext;
        this.principal = provider;
        this.authMethod = null;
        setAuthenticated(false);
    }

    private OAuthAuthenticationToken(Object principal,
                                     OAuthProvider provider,
                                     AuthContext authContext,
                                     AuthMethod authMethod,
                                     Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.provider = provider;
        this.idToken = null;
        this.authContext = authContext;
        this.principal = principal;
        this.authMethod = authMethod;
        setAuthenticated(true);
    }

    public static OAuthAuthenticationToken unauthenticated(OAuthProvider provider,
                                                           String idToken,
                                                           AuthContext context) {
        return new OAuthAuthenticationToken(provider, idToken, context);
    }

    public static OAuthAuthenticationToken authenticated(Object principal,
                                                         OAuthProvider provider,
                                                         AuthContext context,
                                                         AuthMethod method,
                                                         Collection<? extends GrantedAuthority> authorities) {
        return new OAuthAuthenticationToken(principal, provider, context, method, authorities);
    }

    @Override
    public Object getCredentials() {
        return idToken;
    }

    @Override
    public Object getPrincipal() {
        return principal;
    }

    public OAuthProvider getProvider() {
        return provider;
    }

    @Override
    public AuthContext getAuthContext() {
        return authContext;
    }

    @Override
    public AuthMethod getAuthMethod() {
        return authMethod;
    }
}
