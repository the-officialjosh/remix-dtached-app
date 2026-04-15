package com.dtached.auth.facade;

import org.springframework.security.core.AuthenticationException;

/**
 * Thrown by {@code OAuthAuthenticationProvider} when an OAuth login would
 * silently link to an existing password account with the same email.
 *
 * <p>Extends {@link AuthenticationException} directly (not
 * {@code BadCredentialsException}) so the facade can catch it ahead of the
 * generic bad-credentials branch and preserve the specific
 * {@link AuthFailureReason#ACCOUNT_LINK_REQUIRED} reason all the way to
 * {@link AuthResult.Failed}. Parallels the existing role of
 * {@code LockedException} / {@code DisabledException} in the facade catch
 * cascade. See issue #214.
 */
public class AccountLinkRequiredException extends AuthenticationException {
    public AccountLinkRequiredException(String msg) {
        super(msg);
    }
}
