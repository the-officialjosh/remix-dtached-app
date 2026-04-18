package com.dtached.auth.application.facade;

/**
 * Which credential class successfully authenticated a user.
 *
 * <p>Recorded on successful logins to power auditing, login-session tracking,
 * and security analytics (e.g. "X% of logins are passkey-based this week").
 */
public enum AuthMethod {
    PASSWORD,
    OAUTH_GOOGLE,
    WEBAUTHN,
    TOTP,
    OAUTH_APPLE
}
