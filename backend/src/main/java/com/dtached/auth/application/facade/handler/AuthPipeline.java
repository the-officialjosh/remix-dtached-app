package com.dtached.auth.application.facade.handler;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.facade.AccountLinkRequiredException;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthProviderMisregistrationException;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.TotpLockedOutException;
import com.dtached.auth.application.facade.TwoFactorMethod;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.auth.infrastructure.token.FacadeAuthenticationToken;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;

/**
 * Extracted from {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>Holds the cross-credential pipeline every handler (password, OAuth,
 * TOTP, WebAuthn) runs after it has built its specific input token:
 *
 * <ol>
 *   <li>call {@code AuthenticationManager.authenticate(token)}</li>
 *   <li>map each specific {@link AuthenticationException} subclass to the
 *       right {@link AuthResult.Failed} (or {@link AuthResult.LockedOut})</li>
 *   <li>audit the failure reason with a stable {@code subReason} string
 *       (dashboards key on this) while tolerating audit errors</li>
 *   <li>extract the {@link User} principal, reject on contract violations
 *       (non-User principal, non-{@link FacadeAuthenticationToken} return)</li>
 *   <li>branch on 2FA-required and return the right step-up shape, or
 *       delegate to {@link JwtMintingService} for the happy path</li>
 *   <li>audit the success row with the authenticated method name</li>
 * </ol>
 *
 * <p>Keeping this pipeline centralised is why every credential path reliably
 * emits the same audit shape. Per-handler duplication would be the #1 way to
 * accidentally drop an audit row during a future refactor.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AuthPipeline {

    private static final int LOCKOUT_MINUTES = 15;

    private final AuthenticationManager authenticationManager;
    private final DtachedJwtEncoder jwtEncoder;
    private final AuditService auditService;
    private final UserRepository userRepository;
    private final JwtMintingService jwtMintingService;

    /**
     * Run the shared pipeline for a pre-built authentication token.
     *
     * @param input                the credential-specific unauthenticated token
     * @param emailHintForLockout  best-effort email to key the audit row on when
     *                             the provider rejects before the user is loaded;
     *                             may be null for credentials that never carry a
     *                             plaintext email (OAuth, TOTP step-up, WebAuthn).
     */
    public AuthResult authenticateViaManager(AbstractAuthenticationToken input,
                                             String emailHintForLockout) {
        Authentication authed;
        try {
            authed = authenticationManager.authenticate(input);
        } catch (LockedException e) {
            auditAuthFailure(emailHintForLockout, AuthFailureReason.INVALID_CREDENTIALS, "locked");
            return mapLockedException(e);
        } catch (DisabledException e) {
            auditAuthFailure(emailHintForLockout, AuthFailureReason.ACCOUNT_DEACTIVATED, "disabled");
            return new AuthResult.Failed(
                    AuthFailureReason.ACCOUNT_DEACTIVATED,
                    reasonToMessageKey(AuthFailureReason.ACCOUNT_DEACTIVATED));
        } catch (AccountLinkRequiredException e) {
            // #214: OAuthAuthenticationProvider throws this specific subclass
            // ahead of BadCredentialsException so the reason survives the
            // Spring Security round-trip. The generic AuthenticationException
            // catch below would otherwise flatten it to INVALID_CREDENTIALS and
            // hide the "link from account settings" guidance from the client.
            // #410: prefer the targetEmail carried on the exception (populated by
            // OAuthAuthenticationProvider) so the audit row has a non-null
            // entityId even though OAuth flows never supply emailHintForLockout.
            String linkEmail = e.getTargetEmail() != null ? e.getTargetEmail() : emailHintForLockout;
            auditAuthFailure(linkEmail,
                    AuthFailureReason.ACCOUNT_LINK_REQUIRED, "account-link-required");
            return new AuthResult.Failed(
                    AuthFailureReason.ACCOUNT_LINK_REQUIRED,
                    reasonToMessageKey(AuthFailureReason.ACCOUNT_LINK_REQUIRED));
        } catch (TotpLockedOutException e) {
            // #357 — per-user TOTP failure threshold reached. Emit a distinct
            // audit row and expose TOTP_LOCKED_OUT so the HTTP mapper can
            // direct the client to re-login instead of re-presenting the
            // code on the same pending-auth session.
            auditAuthFailure(emailHintForLockout, AuthFailureReason.TOTP_LOCKED_OUT, "totp-locked-out");
            return new AuthResult.Failed(
                    AuthFailureReason.TOTP_LOCKED_OUT,
                    reasonToMessageKey(AuthFailureReason.TOTP_LOCKED_OUT));
        } catch (BadCredentialsException e) {
            auditAuthFailure(emailHintForLockout, AuthFailureReason.INVALID_CREDENTIALS, "bad-credentials");
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    reasonToMessageKey(AuthFailureReason.INVALID_CREDENTIALS));
        } catch (AuthenticationException e) {
            log.warn("Unexpected AuthenticationException: {}", e.getMessage());
            auditAuthFailure(emailHintForLockout, AuthFailureReason.INVALID_CREDENTIALS, "auth-exception");
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    reasonToMessageKey(AuthFailureReason.INVALID_CREDENTIALS));
        }

        if (!(authed.getPrincipal() instanceof User user)) {
            log.error("AuthenticationManager returned unexpected principal type: {}",
                    authed.getPrincipal() != null ? authed.getPrincipal().getClass() : "null");
            return new AuthResult.Failed(
                    AuthFailureReason.AUTH_METHOD_UNAVAILABLE,
                    reasonToMessageKey(AuthFailureReason.AUTH_METHOD_UNAVAILABLE));
        }

        // Every registered provider must return a FacadeAuthenticationToken subclass
        // (the marker carries AuthMethod + AuthContext). Silently defaulting to
        // AuthMethod.PASSWORD when this contract is violated would leak corrupted
        // audit rows for every subsequent WebAuthn / TOTP success — a programming
        // error, not a credential failure, so fail loud rather than degrade.
        if (!(authed instanceof FacadeAuthenticationToken facadeToken)) {
            log.error("AuthenticationManager returned non-FacadeAuthenticationToken: {}",
                    authed.getClass().getName());
            throw new AuthProviderMisregistrationException(
                    "AuthenticationManager returned a non-FacadeAuthenticationToken; "
                            + "every registered AuthenticationProvider must return a "
                            + "FacadeAuthenticationToken subclass.");
        }
        AuthMethod method = facadeToken.getAuthMethod();
        boolean requires2fa = facadeToken.isRequiresSecondFactor();

        if (requires2fa) {
            // #357 — a successful first-factor (password) verification starts
            // a NEW pending-auth session. Reset the per-user TOTP failure
            // counter so any residue from a previously-locked-out attempt
            // does not poison this fresh flow. This is the only safe reset
            // point: resetting inside TotpValidator on success is too late
            // (the validator short-circuits before verifying the code when
            // already locked out), and resetting inside the refresh flow
            // would give bypass opportunities.
            resetTotpFailureCounter(user);

            String pendingToken = jwtEncoder.issuePendingAuthToken(user.getEmail());
            Instant expiry = Instant.now().plus(jwtEncoder.getPendingAuthTtl());
            return new AuthResult.TwoFactorRequired(
                    pendingToken,
                    user.getEmail(),
                    EnumSet.of(TwoFactorMethod.TOTP),
                    expiry);
        }

        auditAuthSuccess(user, method);
        return jwtMintingService.authenticatedResult(user, method);
    }

    private void auditAuthSuccess(User user, AuthMethod method) {
        try {
            auditService.logAction(
                    "USER",
                    user.getId(),
                    "AUTH_SUCCESS",
                    user.getId(),
                    auditService.buildSnapshot("method", method.name()),
                    "Login succeeded via " + method.name());
        } catch (Exception e) {
            // Audit must never block the login response.
            log.error("Failed to audit AUTH_SUCCESS for user #{}", user.getId(), e);
        }
    }

    private void auditAuthFailure(String emailHint, AuthFailureReason reason, String subReason) {
        try {
            // A findByEmail lookup here is intentional — we want the audit row keyed
            // on the user id when resolvable. This is a second index lookup on top of
            // LockoutEventListener's existing one, but both unknown and known emails
            // now pay the same number of queries, so the relative timing does not
            // widen the enumeration oracle RFC E Phase 1 already narrowed (#213).
            Long entityId = null;
            if (emailHint != null && !emailHint.isBlank()) {
                entityId = userRepository.findByEmail(emailHint.toLowerCase().trim())
                        .map(User::getId)
                        .orElse(null);
            }
            auditService.logAction(
                    "USER",
                    entityId,
                    "AUTH_FAILED",
                    entityId,
                    auditService.buildSnapshot("reason", reason.name(), "subReason", subReason),
                    "Login failed: " + reason.name() + " (" + subReason + ")");
        } catch (Exception e) {
            log.error("Failed to audit AUTH_FAILED", e);
        }
    }

    /**
     * Map a Spring {@link LockedException} emitted by
     * {@code PasswordAuthenticationProvider} back to an {@link AuthResult.LockedOut}.
     * The provider stamps the message with "locked-until:&lt;instant&gt;" so we can
     * recover the retry timestamp even when the outer transaction rolled back.
     */
    private AuthResult.LockedOut mapLockedException(LockedException e) {
        Instant retryAfter = Instant.now().plus(Duration.ofMinutes(LOCKOUT_MINUTES));
        String msg = e.getMessage();
        if (msg != null && msg.startsWith("locked-until:")) {
            try {
                LocalDateTime lockedUntil = LocalDateTime.parse(
                        msg.substring("locked-until:".length()));
                retryAfter = lockedUntil.atZone(ZoneId.systemDefault()).toInstant();
            } catch (DateTimeParseException ignored) {
                // keep fallback
            }
        }
        return new AuthResult.LockedOut(retryAfter);
    }

    /**
     * Reset the per-user TOTP failure counter (#357).
     *
     * <p>Called when a new pending-auth session starts so a previously
     * locked-out state does not leak into a fresh attempt. Best-effort: a
     * DB error here does not derail the login response (the user can still
     * see the pending-auth token and retry TOTP — worst case they hit the
     * old residue again and get redirected back to login, which is the
     * expected lockout behaviour).
     */
    private void resetTotpFailureCounter(User user) {
        if (user == null || user.getTotpFailureCount() == null || user.getTotpFailureCount() == 0) {
            return;
        }
        try {
            userRepository.resetTotpFailureCount(user.getId());
            user.setTotpFailureCount(0);
        } catch (Exception e) {
            log.error("Failed to reset TOTP failure counter for user #{}", user.getId(), e);
        }
    }

    /**
     * Shared failure-reason → user-visible message-key table. Handlers reuse
     * this for their own pre-pipeline rejections (e.g. OAuth link invariants).
     */
    public String reasonToMessageKey(AuthFailureReason reason) {
        return switch (reason) {
            case UNKNOWN_PRINCIPAL, INVALID_CREDENTIALS -> "auth.invalid-credentials";
            case ACCOUNT_DEACTIVATED -> "auth.account-deactivated";
            case EMAIL_NOT_CONFIRMED -> "auth.email-not-confirmed";
            case INVALID_TOTP_CODE -> "auth.totp.invalid";
            case INVALID_PENDING_AUTH_TOKEN -> "auth.pending.invalid";
            case INVALID_PROVIDER_TOKEN -> "auth.oauth.invalid";
            case INVALID_ASSERTION -> "auth.webauthn.invalid";
            case EMAIL_NOT_VERIFIED_BY_PROVIDER -> "auth.oauth.unverified";
            case AUTH_METHOD_UNAVAILABLE -> "auth.unavailable";
            case ACCOUNT_LINK_REQUIRED -> "auth.oauth.link-required";
            case OAUTH_LINK_EMAIL_MISMATCH -> "auth.oauth.link.email-mismatch";
            case OAUTH_LINK_SUBJECT_CONFLICT -> "auth.oauth.link.already-linked-elsewhere";
            case OAUTH_LINK_ANOTHER_PROVIDER_BOUND -> "auth.oauth.link.another-provider-bound";
            case TOTP_LOCKED_OUT -> "auth.totp.locked-out";
            case MALFORMED_REQUEST -> "auth.malformed";
        };
    }
}
