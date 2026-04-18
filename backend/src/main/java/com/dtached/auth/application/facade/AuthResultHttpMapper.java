package com.dtached.auth.application.facade;

import com.dtached.auth.api.response.AuthResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.stereotype.Component;

/**
 * Translate a sealed {@link AuthResult} into a {@link ResponseEntity} that
 * preserves the existing AuthResponse wire contract.
 *
 * <p>Controllers call {@link #toResponse(AuthResult)} for login flows that
 * must keep the legacy "success or HTTP 401" behaviour (status codes are
 * mapped by exception handlers downstream). Exhaustive switch on the
 * sealed type means adding a new branch fails at compile time until
 * every caller handles it.
 *
 * <p>The mapper throws the existing Spring Security exceptions on Failed
 * / LockedOut so {@code GlobalExceptionHandler} can continue producing
 * the same JSON payloads the frontend already expects.
 */
@Component
public class AuthResultHttpMapper {

    /**
     * Successful + step-up responses return 200; step-up additionally sets
     * requires2fa=true and the new pendingAuthToken field on AuthResponse.
     *
     * <p>Throws {@link LockedException} on LockedOut and
     * {@link BadCredentialsException} on Failed so the project's existing
     * exception handler is engaged — matches legacy behaviour byte-for-byte.
     */
    public ResponseEntity<AuthResponse> toResponse(AuthResult result) {
        return switch (result) {
            case AuthResult.Authenticated a -> ResponseEntity.ok(a.response());
            case AuthResult.TwoFactorRequired f -> {
                AuthResponse body = AuthResponse.builder()
                        .email(f.email())
                        .requires2fa(true)
                        .pendingAuthToken(f.pendingAuthToken())
                        .build();
                yield ResponseEntity.ok(body);
            }
            case AuthResult.Failed f -> throw new BadCredentialsException(failureMessage(f));
            case AuthResult.LockedOut l -> throw new LockedException(
                    // Intentionally omit failedAttempts from the user-visible message —
                    // a live counter is a weak enumeration aid (attackers know the
                    // threshold anyway). Server-side logging retains the count (#356).
                    "Account is locked for too many failed attempts. "
                            + "Retry after " + l.retryAfter());
        };
    }

    /**
     * Variant used by the passkey endpoint: maps step-up to HTTP 202 because
     * the passkey contract never had a {@code requires2fa} flag and the
     * frontend treats 202 as "try the 2FA endpoint next".
     */
    public ResponseEntity<AuthResponse> toResponseAcceptedForStepUp(AuthResult result) {
        return switch (result) {
            case AuthResult.Authenticated a -> ResponseEntity.ok(a.response());
            case AuthResult.TwoFactorRequired f -> ResponseEntity
                    .status(HttpStatus.ACCEPTED)
                    .body(AuthResponse.builder()
                            .email(f.email())
                            .requires2fa(true)
                            .pendingAuthToken(f.pendingAuthToken())
                            .build());
            case AuthResult.Failed f -> throw new BadCredentialsException(failureMessage(f));
            case AuthResult.LockedOut l -> throw new LockedException(
                    "Account locked. Retry after " + l.retryAfter());
        };
    }

    private String failureMessage(AuthResult.Failed f) {
        return switch (f.reason()) {
            case INVALID_CREDENTIALS, UNKNOWN_PRINCIPAL -> "Invalid email or password";
            case ACCOUNT_DEACTIVATED -> "Account is deactivated";
            case EMAIL_NOT_CONFIRMED -> "Email not confirmed";
            case INVALID_TOTP_CODE -> "Invalid 2FA code";
            case INVALID_PENDING_AUTH_TOKEN -> "Invalid or expired 2FA session";
            case INVALID_PROVIDER_TOKEN, EMAIL_NOT_VERIFIED_BY_PROVIDER -> "Invalid Google token";
            case INVALID_ASSERTION -> "Invalid passkey";
            case AUTH_METHOD_UNAVAILABLE -> "Authentication method unavailable";
            case ACCOUNT_LINK_REQUIRED ->
                    "This email is already registered with a password. Sign in with your "
                            + "password and link Google from account settings.";
            case OAUTH_LINK_EMAIL_MISMATCH ->
                    "The Google account email does not match your Dtached account email.";
            case OAUTH_LINK_SUBJECT_CONFLICT ->
                    "This Google account is already linked to a different Dtached account.";
            case OAUTH_LINK_ANOTHER_PROVIDER_BOUND ->
                    "Your account already has a different OAuth provider linked. "
                            + "Unlink it before connecting a new one.";
            case TOTP_LOCKED_OUT ->
                    "Too many invalid 2FA codes. Please sign in again from the beginning.";
            case MALFORMED_REQUEST -> "Invalid request";
        };
    }
}
