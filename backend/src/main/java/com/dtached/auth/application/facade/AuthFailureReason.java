package com.dtached.auth.application.facade;

import com.dtached.auth.domain.entity.User;
/**
 * Canonical reasons a login attempt can fail.
 *
 * <p>Validators return a reason enum — the facade chooses the user-facing
 * message key. Keeps error taxonomy in one place and lets us differentiate
 * audit events without leaking verification internals to clients.
 */
public enum AuthFailureReason {
    /** User not found for the supplied principal (email/subject). */
    UNKNOWN_PRINCIPAL,
    /** Password/OAuth/WebAuthn signature did not match. */
    INVALID_CREDENTIALS,
    /** Account exists but is deactivated by admin. */
    ACCOUNT_DEACTIVATED,
    /** Email address has not yet been confirmed. */
    EMAIL_NOT_CONFIRMED,
    /** TOTP 6-digit code is incorrect or expired. */
    INVALID_TOTP_CODE,
    /** Pending-auth JWT is absent, expired, or not a step-up token. */
    INVALID_PENDING_AUTH_TOKEN,
    /** Supplied provider token (Google ID token etc.) failed verification. */
    INVALID_PROVIDER_TOKEN,
    /** WebAuthn challenge expired or unknown. */
    INVALID_ASSERTION,
    /** OAuth provider returned an unverified email claim. */
    EMAIL_NOT_VERIFIED_BY_PROVIDER,
    /**
     * Per-user TOTP failure counter has crossed the threshold (#357).
     * The pending-auth token is effectively invalidated; the user must
     * start the login flow over from scratch (password + TOTP).
     */
    TOTP_LOCKED_OUT,
    /** Feature is disabled or misconfigured (e.g. missing Google client id). */
    AUTH_METHOD_UNAVAILABLE,
    /**
     * OAuth login matched an existing local (password) account by email, but
     * the two have not been explicitly linked by the user. Fail closed so that
     * an attacker who controls a matching Google account cannot silently
     * co-opt the password account — the user must log in with password and
     * link Google from account settings (tracks #214).
     */
    ACCOUNT_LINK_REQUIRED,
    /**
     * The Google ID token's email does not match the current user's email.
     * Linking is only allowed when the Google account email equals the
     * authenticated user's email (case-insensitive). See issue #408.
     */
    OAUTH_LINK_EMAIL_MISMATCH,
    /**
     * The Google subject ({@code sub}) is already bound to a different user
     * account. Each Google account may only be linked to one Dtached account.
     * See issue #408.
     */
    OAUTH_LINK_SUBJECT_CONFLICT,
    /**
     * The current user already has a DIFFERENT OAuth provider linked.
     * v1 policy: one user = one linked OAuth provider (single-column schema).
     * Linking a second provider requires a {@code UserOAuthLink} join table
     * which is out of scope for v1. See issue #574.
     */
    OAUTH_LINK_ANOTHER_PROVIDER_BOUND,
    /** Malformed request payload (missing fields, bad format). */
    MALFORMED_REQUEST
}
