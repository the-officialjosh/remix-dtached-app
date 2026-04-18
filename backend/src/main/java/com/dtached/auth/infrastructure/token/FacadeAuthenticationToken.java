package com.dtached.auth.infrastructure.token;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;

/**
 * Marker interface for the {@link org.springframework.security.core.Authentication}
 * token types the facade feeds to its {@code AuthenticationManager}. Lets
 * event listeners (e.g. {@code LoginTrackingListener}) and the facade itself
 * extract the shared metadata without an {@code instanceof} ladder.
 *
 * <p>Implementations:
 * <ul>
 *   <li>{@link PasswordAuthenticationToken}</li>
 *   <li>{@link OAuthAuthenticationToken}</li>
 *   <li>{@link TotpAuthenticationToken}</li>
 *   <li>{@link WebAuthnAuthenticationToken}</li>
 * </ul>
 */
public interface FacadeAuthenticationToken {

    AuthContext getAuthContext();

    AuthMethod getAuthMethod();

    default boolean isRequiresSecondFactor() {
        return false;
    }
}
