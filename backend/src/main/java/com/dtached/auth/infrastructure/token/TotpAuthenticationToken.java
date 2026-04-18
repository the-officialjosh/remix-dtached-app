package com.dtached.auth.infrastructure.token;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import com.dtached.auth.domain.entity.User;

/**
 * Spring {@link org.springframework.security.core.Authentication} token for
 * a TOTP step-up challenge. The pending-auth JWT carries the email claim;
 * the {@code code} is the 6-digit TOTP code.
 *
 * <p>Before authentication: {@code principal = pendingAuthToken},
 * {@code credentials = code}.
 *
 * <p>After authentication (via {@code TotpAuthenticationProvider}):
 * {@code principal = User}, {@code credentials = null}, authorities derived
 * from the user's role.
 */
public class TotpAuthenticationToken extends AbstractAuthenticationToken
        implements FacadeAuthenticationToken {

    private final transient String pendingAuthToken;
    private final transient String code;
    private final transient AuthContext authContext;
    private final transient Object principal;
    private final transient AuthMethod authMethod;

    private TotpAuthenticationToken(String pendingAuthToken,
                                    String code,
                                    AuthContext authContext) {
        super(java.util.List.of());
        this.pendingAuthToken = pendingAuthToken;
        this.code = code;
        this.authContext = authContext;
        this.principal = pendingAuthToken;
        this.authMethod = null;
        setAuthenticated(false);
    }

    private TotpAuthenticationToken(Object principal,
                                    AuthContext authContext,
                                    AuthMethod authMethod,
                                    Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.pendingAuthToken = null;
        this.code = null;
        this.authContext = authContext;
        this.principal = principal;
        this.authMethod = authMethod;
        setAuthenticated(true);
    }

    public static TotpAuthenticationToken unauthenticated(String pendingAuthToken,
                                                          String code,
                                                          AuthContext context) {
        return new TotpAuthenticationToken(pendingAuthToken, code, context);
    }

    public static TotpAuthenticationToken authenticated(Object principal,
                                                        AuthContext context,
                                                        AuthMethod method,
                                                        Collection<? extends GrantedAuthority> authorities) {
        return new TotpAuthenticationToken(principal, context, method, authorities);
    }

    @Override
    public Object getCredentials() {
        return code;
    }

    @Override
    public Object getPrincipal() {
        return principal;
    }

    public String getPendingAuthToken() {
        return pendingAuthToken;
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
