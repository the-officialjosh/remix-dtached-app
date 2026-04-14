package com.dtached.auth.facade.impl;

import com.dtached.auth.facade.AuthCredential;
import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.AuthResult;
import com.dtached.auth.facade.AuthenticationFacade;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.OAuthCredential;
import com.dtached.auth.facade.PasswordCredential;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.auth.facade.TwoFactorMethod;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.auth.spring.jwt.DtachedJwtEncoder;
import com.dtached.auth.spring.token.FacadeAuthenticationToken;
import com.dtached.auth.spring.token.OAuthAuthenticationToken;
import com.dtached.auth.spring.token.PasswordAuthenticationToken;
import com.dtached.auth.spring.token.TotpAuthenticationToken;
import com.dtached.dto.AuthResponse;
import com.dtached.model.RefreshToken;
import com.dtached.model.User;
import com.dtached.repository.RefreshTokenRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.LoginTrackingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.Map;
import java.util.Optional;

/**
 * Default implementation of the {@link AuthenticationFacade}.
 *
 * <p>RFC E Phase 2 routing:
 * <ul>
 *   <li>{@link PasswordCredential} (flag on), {@link OAuthCredential}, and
 *       {@link TotpStepUpCredential} → routed through Spring Security's
 *       {@link AuthenticationManager} via the matching
 *       {@link FacadeAuthenticationToken} subclass. The {@code ProviderManager}
 *       publishes success/failure events that {@code LoginTrackingListener}
 *       and {@code LockoutEventListener} consume.</li>
 *   <li>{@link PasswordCredential} (flag off) → legacy validator-registry
 *       path for emergency rollback. Lockout is not active on this path.</li>
 *   <li>{@link WebAuthnCredential} → legacy validator-registry path. Phase 3
 *       will migrate WebAuthn through {@code AuthenticationManager}.</li>
 * </ul>
 *
 * <p>Refresh + logout are unchanged from RFC D.
 */
@Service
@Slf4j
public class DefaultAuthenticationFacade implements AuthenticationFacade {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    private final Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> registry;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthenticationManager authenticationManager;
    private final DtachedJwtEncoder jwtEncoder;
    private final LoginTrackingService loginTrackingService;
    private final boolean springSecurityEnabled;

    public DefaultAuthenticationFacade(
            Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> validatorRegistry,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuthenticationManager authenticationManager,
            DtachedJwtEncoder jwtEncoder,
            LoginTrackingService loginTrackingService,
            @Value("${app.auth.spring-security-enabled:true}") boolean springSecurityEnabled
    ) {
        this.registry = validatorRegistry;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.loginTrackingService = loginTrackingService;
        this.springSecurityEnabled = springSecurityEnabled;
    }

    @Override
    @Transactional
    public AuthResult authenticate(AuthCredential credential) {
        return switch (credential) {
            case PasswordCredential pc -> springSecurityEnabled
                    ? authenticateViaManager(
                            PasswordAuthenticationToken.unauthenticated(
                                    pc.email(), pc.password(), pc.context()),
                            pc.email())
                    : authenticateLegacy(credential);
            case OAuthCredential oc -> authenticateViaManager(
                    OAuthAuthenticationToken.unauthenticated(
                            oc.provider(), oc.idToken(), oc.context()),
                    null);
            case TotpStepUpCredential tc -> authenticateViaManager(
                    TotpAuthenticationToken.unauthenticated(
                            tc.pendingAuthToken(), tc.code(), tc.context()),
                    null);
            case WebAuthnCredential wc -> authenticateLegacy(credential);
        };
    }

    // ─────────────────────── Spring Security driven path ───────────────────────

    private AuthResult authenticateViaManager(AbstractAuthenticationToken input,
                                              String emailHintForLockout) {
        Authentication authed;
        try {
            authed = authenticationManager.authenticate(input);
        } catch (LockedException e) {
            return mapLockedException(e, emailHintForLockout);
        } catch (DisabledException e) {
            return new AuthResult.Failed(
                    AuthFailureReason.ACCOUNT_DEACTIVATED,
                    reasonToMessageKey(AuthFailureReason.ACCOUNT_DEACTIVATED));
        } catch (BadCredentialsException e) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    reasonToMessageKey(AuthFailureReason.INVALID_CREDENTIALS));
        } catch (AuthenticationException e) {
            log.warn("Unexpected AuthenticationException: {}", e.getMessage());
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

        AuthMethod method = AuthMethod.PASSWORD;
        boolean requires2fa = false;
        if (authed instanceof FacadeAuthenticationToken facadeToken) {
            if (facadeToken.getAuthMethod() != null) {
                method = facadeToken.getAuthMethod();
            }
            requires2fa = facadeToken.isRequiresSecondFactor();
        } else {
            // Defensive: every production provider we register returns a
            // FacadeAuthenticationToken subclass. Hitting this branch means
            // some new provider slipped in without implementing the marker,
            // and the caller would get the wrong AuthMethod on their result.
            log.warn("AuthenticationManager returned non-FacadeAuthenticationToken ({}); "
                    + "AuthMethod defaults to PASSWORD. Register a FacadeAuthenticationToken "
                    + "subclass for this provider.", authed.getClass().getName());
        }

        if (requires2fa) {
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

        AuthResponse response = buildAuthResponse(user, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                refreshTokenStr,
                accessExpiry,
                method,
                response);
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
        int attempts = MAX_FAILED_ATTEMPTS;
        if (email != null && !email.isBlank()) {
            attempts = userRepository.findByEmail(email.toLowerCase().trim())
                    .map(User::getFailedLoginAttempts)
                    .orElse(MAX_FAILED_ATTEMPTS);
        }
        return new AuthResult.LockedOut(retryAfter, attempts);
    }

    // ───────────── Legacy registry branch — WebAuthn + flag-off Password ─────────────

    @SuppressWarnings({"unchecked", "rawtypes"})
    private AuthResult authenticateLegacy(AuthCredential credential) {
        CredentialValidator validator = registry.get(credential.getClass());
        if (validator == null) {
            log.error("No validator registered for credential class {}", credential.getClass().getName());
            return new AuthResult.Failed(
                    AuthFailureReason.AUTH_METHOD_UNAVAILABLE,
                    reasonToMessageKey(AuthFailureReason.AUTH_METHOD_UNAVAILABLE));
        }
        CredentialValidator.ValidationOutcome outcome = validator.validate(credential);

        if (outcome instanceof CredentialValidator.ValidationOutcome.Rejected rejected) {
            return new AuthResult.Failed(rejected.reason(), reasonToMessageKey(rejected.reason()));
        }

        CredentialValidator.ValidationOutcome.Verified verified =
                (CredentialValidator.ValidationOutcome.Verified) outcome;
        User user = verified.user();

        if (verified.requiresSecondFactor()) {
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

        trackLoginSession(user, credential, verified.method());

        AuthResponse response = buildAuthResponse(user, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                refreshTokenStr,
                accessExpiry,
                verified.method(),
                response);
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
        if (found.isEmpty() || !found.get().isUsable()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.invalid");
        }

        RefreshToken rt = found.get();
        rt.setRevoked(true);
        refreshTokenRepository.save(rt);

        User user = rt.getUser();
        String accessToken = jwtEncoder.issueAccessToken(user);
        String newRefresh = issueRefreshToken(user);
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

    @Override
    @Transactional
    public void logout(String refreshToken, AuthContext context) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.revokeByToken(refreshToken);
            log.info("Refresh token revoked on logout");
        }
    }

    // ───────────────────────── Helpers ─────────────────────────

    private String issueRefreshToken(User user) {
        String tokenStr = jwtEncoder.issueRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(tokenStr)
                .user(user)
                .expiresAt(LocalDateTime.now().plusSeconds(jwtEncoder.getRefreshExpirationMs() / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return tokenStr;
    }

    private void trackLoginSession(User user, AuthCredential credential, AuthMethod method) {
        try {
            loginTrackingService.trackFacadeLogin(user, credential.context(), method);
        } catch (Exception e) {
            log.error("Failed to track login session for {}", user.getEmail(), e);
        }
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
            case MALFORMED_REQUEST -> "auth.malformed";
        };
    }
}
