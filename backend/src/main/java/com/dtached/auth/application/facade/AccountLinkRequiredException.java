package com.dtached.auth.application.facade;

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
 *
 * <p>#410: carries the {@code targetEmail} of the existing account so the
 * facade can resolve the userId and write a non-null {@code entityId} on
 * the {@code AUTH_FAILED} audit row.
 */
public class AccountLinkRequiredException extends AuthenticationException {

    /** The email of the existing account that blocked the silent link. May be {@code null}. */
    private final String targetEmail;

    /** Legacy constructor (no email hint). */
    public AccountLinkRequiredException(String msg) {
        super(msg);
        this.targetEmail = null;
    }

    /** Preferred constructor — carries the targeted email for audit enrichment. */
    public AccountLinkRequiredException(String msg, String targetEmail) {
        super(msg);
        this.targetEmail = targetEmail;
    }

    /** Returns the email of the existing account, or {@code null} if not provided. */
    public String getTargetEmail() {
        return targetEmail;
    }
}
