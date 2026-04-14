package com.dtached.auth.spring.token;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthMethod;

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
 * </ul>
 * WebAuthn still runs on the legacy validator-registry branch and does not
 * implement this marker until Phase 3.
 */
public interface FacadeAuthenticationToken {

    AuthContext getAuthContext();

    AuthMethod getAuthMethod();

    default boolean isRequiresSecondFactor() {
        return false;
    }
}
