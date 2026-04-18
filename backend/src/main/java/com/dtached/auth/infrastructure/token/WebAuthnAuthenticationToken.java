package com.dtached.auth.infrastructure.token;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import com.dtached.auth.domain.entity.User;

/**
 * Spring {@link org.springframework.security.core.Authentication} token for a
 * WebAuthn / passkey assertion.
 *
 * <p>Before authentication: {@code principal = challengeId},
 * {@code credentials = responseJson} (the raw client-supplied
 * {@code PublicKeyCredential} payload). After authentication:
 * {@code principal = User}, {@code credentials = null}, authorities derived
 * from the user's role.
 *
 * <p>The actual cryptographic verification is done by Yubico's
 * {@code RelyingParty.finishAssertion(...)} inside
 * {@code WebAuthnValidator} — this token class only carries data between
 * the facade and {@code WebAuthnAuthenticationProvider}.
 */
public class WebAuthnAuthenticationToken extends AbstractAuthenticationToken
        implements FacadeAuthenticationToken {

    private final transient String challengeId;
    private final transient String responseJson;
    private final transient AuthContext authContext;
    private final transient Object principal;
    private final transient AuthMethod authMethod;

    private WebAuthnAuthenticationToken(String challengeId,
                                        String responseJson,
                                        AuthContext authContext) {
        super(java.util.List.of());
        this.challengeId = challengeId;
        this.responseJson = responseJson;
        this.authContext = authContext;
        this.principal = challengeId;
        this.authMethod = null;
        setAuthenticated(false);
    }

    private WebAuthnAuthenticationToken(Object principal,
                                        AuthContext authContext,
                                        AuthMethod authMethod,
                                        Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.challengeId = null;
        this.responseJson = null;
        this.authContext = authContext;
        this.principal = principal;
        this.authMethod = authMethod;
        setAuthenticated(true);
    }

    public static WebAuthnAuthenticationToken unauthenticated(String challengeId,
                                                              String responseJson,
                                                              AuthContext context) {
        return new WebAuthnAuthenticationToken(challengeId, responseJson, context);
    }

    public static WebAuthnAuthenticationToken authenticated(Object principal,
                                                            AuthContext context,
                                                            AuthMethod method,
                                                            Collection<? extends GrantedAuthority> authorities) {
        return new WebAuthnAuthenticationToken(principal, context, method, authorities);
    }

    @Override
    public Object getCredentials() {
        return responseJson;
    }

    @Override
    public Object getPrincipal() {
        return principal;
    }

    public String getChallengeId() {
        return challengeId;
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
