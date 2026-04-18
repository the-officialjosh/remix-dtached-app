package com.dtached.auth.application.facade.impl;

import com.dtached.auth.application.facade.AccountLinkRequiredException;
import com.dtached.auth.application.facade.AuthCredential;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthProviderMisregistrationException;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpLockedOutException;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.application.facade.TwoFactorMethod;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.domain.enums.AuthProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.token.FacadeAuthenticationToken;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
import com.dtached.auth.api.response.AuthResponse;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.NotificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Default implementation of the {@link AuthenticationFacade}.
 *
 * <p>RFC E complete: every credential type routes through Spring
 * Security's {@link AuthenticationManager}:
 * <ul>
 *   <li>{@link PasswordCredential} → {@link PasswordAuthenticationToken}
 *       → {@code PasswordAuthenticationProvider}</li>
 *   <li>{@link OAuthCredential} → {@code OAuthAuthenticationToken}
 *       → {@code OAuthAuthenticationProvider}</li>
 *   <li>{@link TotpStepUpCredential} → {@code TotpAuthenticationToken}
 *       → {@code TotpAuthenticationProvider}</li>
 *   <li>{@link WebAuthnCredential} → {@code WebAuthnAuthenticationToken}
 *       → {@code WebAuthnAuthenticationProvider}</li>
 * </ul>
 *
 * <p>Lockout counters, login tracking, and failure-side bookkeeping are
 * driven by event listeners
 * ({@code LockoutEventListener}, {@code LoginTrackingListener}) on the
 * {@code AuthenticationSuccessEvent} / {@code AuthenticationFailureBadCredentialsEvent}
 * fired by {@code ProviderManager}. The facade's only job is to mint JWTs
 * and assemble the {@link AuthResult} from the authenticated principal.
 *
 * <p>Refresh + logout are unchanged from RFC D.
 */
@Service
@Slf4j
public class DefaultAuthenticationFacade implements AuthenticationFacade {

    private static final int LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthenticationManager authenticationManager;
    private final DtachedJwtEncoder jwtEncoder;
    private final AuditService auditService;
    private final List<OAuthTokenVerifier> verifiers;
    private final NotificationPort notificationPort;

    public DefaultAuthenticationFacade(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuthenticationManager authenticationManager,
            DtachedJwtEncoder jwtEncoder,
            AuditService auditService,
            List<OAuthTokenVerifier> verifiers,
            NotificationPort notificationPort
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.auditService = auditService;
        this.verifiers = verifiers;
        this.notificationPort = notificationPort;
    }

    @Override
    @Transactional
    public AuthResult authenticate(AuthCredential credential) {
        return switch (credential) {
            case PasswordCredential pc -> authenticateViaManager(
                    PasswordAuthenticationToken.unauthenticated(
                            pc.email(), pc.password(), pc.context()),
                    pc.email());
            case OAuthCredential oc -> authenticateViaManager(
                    OAuthAuthenticationToken.unauthenticated(
                            oc.provider(), oc.idToken(), oc.context()),
                    null);
            case TotpStepUpCredential tc -> authenticateViaManager(
                    TotpAuthenticationToken.unauthenticated(
                            tc.pendingAuthToken(), tc.code(), tc.context()),
                    null);
            case WebAuthnCredential wc -> authenticateViaManager(
                    WebAuthnAuthenticationToken.unauthenticated(
                            wc.challengeId(), wc.responseJson(), wc.context()),
                    null);
        };
    }

    private AuthResult authenticateViaManager(AbstractAuthenticationToken input,
                                              String emailHintForLockout) {
        Authentication authed;
        try {
            authed = authenticationManager.authenticate(input);
        } catch (LockedException e) {
            auditAuthFailure(emailHintForLockout, AuthFailureReason.INVALID_CREDENTIALS, "locked");
            return mapLockedException(e, emailHintForLockout);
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

        String accessToken = jwtEncoder.issueAccessToken(user);
        String refreshTokenStr = issueRefreshToken(user);
        Instant accessExpiry = Instant.now().plusMillis(jwtEncoder.getAccessExpirationMs());

        auditAuthSuccess(user, method);

        AuthResponse response = buildAuthResponse(user, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                refreshTokenStr,
                accessExpiry,
                method,
                response);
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
    private AuthResult.LockedOut mapLockedException(LockedException e, String email) {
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

    // ───────────────────────── Refresh + logout (unchanged) ─────────────────────────

    @Override
    @Transactional
    public AuthResult refresh(String refreshTokenStr, AuthContext context) {
        if (refreshTokenStr == null || refreshTokenStr.isBlank()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.missing");
        }

        Optional<RefreshToken> found = refreshTokenRepository.findByToken(refreshTokenStr);
        if (found.isEmpty()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.invalid");
        }

        RefreshToken rt = found.get();

        // #357 — replay detection. A token found but already revoked means the
        // chain has rotated past it; the presenter either is (a) a legitimate
        // client that raced its own rotation (rare — both tokens reach the
        // server within a few ms) or (b) an attacker replaying a stolen,
        // previously-rotated refresh token.
        //
        // We cannot distinguish (a) from (b) from this side of the wire, so
        // per RFC 6749 §10.4 we always treat a revoked-token replay as a
        // compromise signal: revoke every still-live sibling in the family,
        // audit, and notify the user. The legitimate client retry cost is a
        // forced re-login — a tolerable price for defense against an actual
        // token-theft chain.
        if (Boolean.TRUE.equals(rt.getRevoked())) {
            handleRefreshTokenReplay(rt);
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.replay-detected");
        }

        if (rt.isExpired()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.invalid");
        }

        rt.revoke();
        refreshTokenRepository.save(rt);

        User user = rt.getUser();
        String accessToken = jwtEncoder.issueAccessToken(user);
        // Rotated token inherits the family id — every descendant of the
        // original login shares it so a later replay detection can revoke
        // the whole chain.
        String newRefresh = issueRefreshToken(user, rt.getFamilyId());
        Instant accessExpiry = Instant.now().plusMillis(jwtEncoder.getAccessExpirationMs());

        log.info("TOKEN REFRESHED for {} (userId={})", user.getEmail(), user.getId());
        AuthResponse response = buildAuthResponse(user, accessToken, newRefresh);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                newRefresh,
                accessExpiry,
                AuthMethod.PASSWORD,
                response);
    }

    /**
     * Handle a presented-but-already-revoked refresh token (#357) — revoke
     * the entire rotation family, emit an audit event, and push a notification
     * to the user about the suspicious activity. Best-effort: any step that
     * throws is logged but does not short-circuit the caller's rejection
     * response.
     */
    private void handleRefreshTokenReplay(RefreshToken rt) {
        UUID familyId = rt.getFamilyId();
        User user = rt.getUser();
        Long userId = user != null ? user.getId() : null;

        int revokedCount = 0;
        try {
            revokedCount = refreshTokenRepository.revokeFamily(familyId);
        } catch (Exception e) {
            log.error("Failed to revoke refresh-token family {} on replay", familyId, e);
        }

        log.warn("REFRESH_TOKEN_REPLAY_DETECTED userId={} familyId={} revokedSiblings={}",
                userId, familyId, revokedCount);

        try {
            auditService.logAction(
                    "USER",
                    userId,
                    "REFRESH_TOKEN_REPLAY_DETECTED",
                    userId,
                    auditService.buildSnapshot(
                            "familyId", familyId.toString(),
                            "revokedSiblings", revokedCount),
                    "Replay of a previously-rotated refresh token detected; "
                            + "family revoked (" + revokedCount + " sibling tokens).");
        } catch (Exception e) {
            log.error("Failed to audit REFRESH_TOKEN_REPLAY_DETECTED for user #{}", userId, e);
        }

        if (userId != null) {
            try {
                notificationPort.send(
                        userId,
                        "SECURITY_ALERT",
                        "Suspicious activity detected",
                        "We detected a replay of a previously-used refresh token. "
                                + "All active sessions for your account have been revoked. "
                                + "Please log in again.",
                        null);
            } catch (Exception e) {
                log.error("Failed to notify user #{} about refresh-token replay", userId, e);
            }
        }
    }

    @Override
    @Transactional
    public void logout(String refreshToken, AuthContext context) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.revokeByToken(refreshToken);
            log.info("Refresh token revoked on logout");
        }
    }

    // ───────────────────────── OAuth account linking (#408 / #574) ──────────────────

    /**
     * Link an OAuth provider account to {@code currentUser}.
     *
     * <p>Selects the right {@link OAuthTokenVerifier} via {@code supports(provider)},
     * enriches the payload with credential-supplied names (Apple one-time payload),
     * then runs the standard link invariants (email match, sub-conflict, idempotency).
     *
     * <p>{@code provider} defaults to {@code GOOGLE} at the DTO layer for backward
     * compat with older frontends that omit the field.
     */
    @Override
    @Transactional
    public AuthResult linkOAuth(User currentUser, String idToken, OAuthProvider provider,
                                String firstName, String lastName) {
        // 1. Find the right verifier for the requested provider
        OAuthTokenVerifier verifier = verifiers.stream()
                .filter(v -> v.supports(provider))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No verifier for " + provider));

        // 2. Verify the token
        JsonNode payload;
        try {
            payload = verifier.verify(provider, idToken);
        } catch (IllegalStateException e) {
            log.warn("OAuth link: verifier unavailable for user #{}: {}", currentUser.getId(), e.getMessage());
            return new AuthResult.Failed(
                    AuthFailureReason.AUTH_METHOD_UNAVAILABLE,
                    reasonToMessageKey(AuthFailureReason.AUTH_METHOD_UNAVAILABLE));
        } catch (org.springframework.security.authentication.BadCredentialsException e) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_PROVIDER_TOKEN,
                    reasonToMessageKey(AuthFailureReason.INVALID_PROVIDER_TOKEN));
        }

        // 3. Enrich payload with credential-supplied names (Apple one-time name payload).
        //    Only overwrites when non-blank — null/blank from repeat Apple sign-ins must
        //    not clobber names the verifier may have returned.
        if (payload instanceof ObjectNode mutable) {
            if (firstName != null && !firstName.isBlank()) {
                mutable.put("given_name", firstName);
            }
            if (lastName != null && !lastName.isBlank()) {
                mutable.put("family_name", lastName);
            }
        }

        if (!payload.has("email_verified") || !payload.get("email_verified").asBoolean()) {
            return new AuthResult.Failed(
                    AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER,
                    reasonToMessageKey(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER));
        }

        if (!payload.has("email") || !payload.has("sub")) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_PROVIDER_TOKEN,
                    reasonToMessageKey(AuthFailureReason.INVALID_PROVIDER_TOKEN));
        }

        String tokenEmail = payload.get("email").asText().toLowerCase().trim();
        String subject = payload.get("sub").asText();

        // 4a. Cross-provider guard (v1 invariant: one user = one linked OAuth provider).
        //     Triggers only when the user already has a DIFFERENT provider linked.
        //     Same-provider re-link (idempotent) still proceeds — the sub-conflict
        //     check below handles the identity confirmation for that case.
        AuthProvider existing = currentUser.getAuthProvider();
        if (existing != null
                && existing != AuthProvider.LOCAL
                && existing != mapToAuthProvider(provider)) {
            log.warn("OAuth link cross-provider rejected: user #{} has {} linked, tried to link {}",
                    currentUser.getId(), existing, provider);
            return new AuthResult.Failed(
                    AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND,
                    reasonToMessageKey(AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND));
        }

        // 4. Email must match the authenticated user's email (case-insensitive)
        if (!currentUser.getEmail().toLowerCase().trim().equals(tokenEmail)) {
            log.warn("OAuth link email mismatch: user #{} ({}) tried to link {} account for {}",
                    currentUser.getId(), currentUser.getEmail(), provider, tokenEmail);
            return new AuthResult.Failed(
                    AuthFailureReason.OAUTH_LINK_EMAIL_MISMATCH,
                    "auth.oauth.link.email-mismatch");
        }

        // 5. Resolve domain-level AuthProvider from the facade-level OAuthProvider
        AuthProvider authProvider = mapToAuthProvider(provider);

        // 6. Check if this subject is already bound to a different user
        Optional<User> existingOwner = userRepository.findByAuthProviderAndProviderId(
                authProvider, subject);
        if (existingOwner.isPresent() && !existingOwner.get().getId().equals(currentUser.getId())) {
            log.warn("OAuth link subject conflict: {} sub {} already linked to user #{}; rejected for user #{}",
                    provider, subject, existingOwner.get().getId(), currentUser.getId());
            return new AuthResult.Failed(
                    AuthFailureReason.OAUTH_LINK_SUBJECT_CONFLICT,
                    "auth.oauth.link.already-linked-elsewhere");
        }

        // 7. Idempotent: already linked to this same user — return success without a write
        AuthMethod method = authMethodFor(provider);
        if (existingOwner.isPresent()) {
            log.info("OAuth link: user #{} already has {} subject {} linked (idempotent)",
                    currentUser.getId(), provider, subject);
            String accessToken = jwtEncoder.issueAccessToken(currentUser);
            String refreshTokenStr = issueRefreshToken(currentUser);
            Instant accessExpiry = Instant.now().plusMillis(jwtEncoder.getAccessExpirationMs());
            AuthResponse response = buildAuthResponse(currentUser, accessToken, refreshTokenStr);
            return new AuthResult.Authenticated(
                    currentUser.getId(), accessToken, refreshTokenStr, accessExpiry,
                    method, response);
        }

        // 8. Happy path: write provider + subject, audit, issue fresh tokens
        currentUser.setAuthProvider(authProvider);
        currentUser.setProviderId(subject);
        userRepository.save(currentUser);

        try {
            auditService.logAction(
                    "USER",
                    currentUser.getId(),
                    "OAUTH_LINKED",
                    currentUser.getId(),
                    auditService.buildSnapshot("provider", provider.name(), "subject", subject),
                    provider.name() + " account linked to user #" + currentUser.getId());
        } catch (Exception e) {
            log.error("Failed to audit OAUTH_LINKED for user #{}", currentUser.getId(), e);
        }

        log.info("OAUTH_LINKED: user #{} ({}) linked {} subject {}", currentUser.getId(),
                currentUser.getEmail(), provider, subject);

        String accessToken = jwtEncoder.issueAccessToken(currentUser);
        String refreshTokenStr = issueRefreshToken(currentUser);
        Instant accessExpiry = Instant.now().plusMillis(jwtEncoder.getAccessExpirationMs());
        AuthResponse response = buildAuthResponse(currentUser, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                currentUser.getId(), accessToken, refreshTokenStr, accessExpiry,
                method, response);
    }

    /**
     * Maps a facade-level {@link OAuthProvider} to the persistence-level {@link AuthProvider}.
     * Exhaustive switch — compiler enforces coverage of every provider.
     */
    private static AuthProvider mapToAuthProvider(OAuthProvider provider) {
        return switch (provider) {
            case GOOGLE -> AuthProvider.GOOGLE;
            case APPLE -> AuthProvider.APPLE;
        };
    }

    /**
     * Maps an {@link OAuthProvider} to its corresponding {@link AuthMethod}.
     * Exhaustive switch — compiler enforces coverage of every provider.
     */
    private static AuthMethod authMethodFor(OAuthProvider provider) {
        return switch (provider) {
            case GOOGLE -> AuthMethod.OAUTH_GOOGLE;
            case APPLE -> AuthMethod.OAUTH_APPLE;
        };
    }

    // ───────────────────────── Helpers ─────────────────────────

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
     * Initial-login variant — a brand new rotation chain. The builder default
     * on {@link RefreshToken#familyId} generates a fresh UUID.
     */
    private String issueRefreshToken(User user) {
        return issueRefreshToken(user, UUID.randomUUID());
    }

    /**
     * Rotation variant — the new token is stamped with the parent token's
     * {@code familyId} so #357 replay detection can revoke the chain.
     */
    private String issueRefreshToken(User user, UUID familyId) {
        String tokenStr = jwtEncoder.issueRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(tokenStr)
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusSeconds(jwtEncoder.getRefreshExpirationMs() / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return tokenStr;
    }

    private AuthResponse buildAuthResponse(User user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .photoUrl(user.getPhotoUrl())
                .userId(user.getId())
                .userTag(user.getUserTag())
                .emailConfirmed(Boolean.TRUE.equals(user.getEmailConfirmed()))
                .needsRole(user.getRole() == null)
                .mustResetPassword(Boolean.TRUE.equals(user.getMustResetPassword()))
                .notifyTeamRequests(Boolean.TRUE.equals(user.getNotifyTeamRequests()))
                .notifyMatchUpdates(Boolean.TRUE.equals(user.getNotifyMatchUpdates()))
                .notifyEventEligibility(Boolean.TRUE.equals(user.getNotifyEventEligibility()))
                .notifyRosterLocks(Boolean.TRUE.equals(user.getNotifyRosterLocks()))
                .twoFactorEnabled(Boolean.TRUE.equals(user.getTwoFactorEnabled()))
                .accountType(user.getAccountType() != null ? user.getAccountType().name() : null)
                .createdAt(user.getCreatedAt() != null ? user.getCreatedAt().toString() : null)
                .oauthLinked(user.getAuthProvider() != null && user.getAuthProvider() != AuthProvider.LOCAL
                        && user.getProviderId() != null && !user.getProviderId().isBlank())
                .build();
    }

    private String reasonToMessageKey(AuthFailureReason reason) {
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
