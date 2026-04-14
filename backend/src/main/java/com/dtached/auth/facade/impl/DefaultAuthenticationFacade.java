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
import com.dtached.dto.AuthResponse;
import com.dtached.model.RefreshToken;
import com.dtached.model.User;
import com.dtached.repository.RefreshTokenRepository;
import com.dtached.repository.UserRepository;
import com.dtached.security.JwtService;
import com.dtached.service.EmailService;
import com.dtached.service.LoginTrackingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Default implementation of the {@link AuthenticationFacade}.
 *
 * <p>Owns the cross-cutting login pipeline so the four validators stay
 * narrow: lockout check, dispatch, step-up detection, JWT issuance,
 * login-session tracking, audit logging.
 *
 * <p>Dispatch is registry-based — adding a 5th auth mode does not
 * require editing this class. The pipeline is:
 *
 * <pre>
 *   1. authenticate()
 *      → resolveLockout(credential)       // by email when available
 *      → dispatch(credential)             // validator.validate()
 *      → onFailure: engage lockout        // count, maybe lock, persist
 *      → onVerified + requires2FA: issue pending-auth token
 *      → onVerified: issue access + refresh, track session, audit
 * </pre>
 */
@Service
@Slf4j
public class DefaultAuthenticationFacade implements AuthenticationFacade {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    private final Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> registry;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final LoginTrackingService loginTrackingService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    public DefaultAuthenticationFacade(
            Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> validatorRegistry,
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            JwtService jwtService,
            EmailService emailService,
            LoginTrackingService loginTrackingService
    ) {
        this.registry = validatorRegistry;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.loginTrackingService = loginTrackingService;
    }

    @Override
    @Transactional
    public AuthResult authenticate(AuthCredential credential) {
        // 1. Lockout check by best-effort principal lookup
        Optional<User> lockoutTarget = resolveLockoutTarget(credential);
        if (lockoutTarget.isPresent()) {
            AuthResult lockedOut = checkLockout(lockoutTarget.get());
            if (lockedOut != null) {
                return lockedOut;
            }
        }

        // 2. Dispatch to the matching validator
        CredentialValidator.ValidationOutcome outcome = dispatch(credential);

        // 3. Handle outcome
        if (outcome instanceof CredentialValidator.ValidationOutcome.Rejected rejected) {
            lockoutTarget.ifPresent(u -> engageLockoutAfterFailure(u, credential.context()));
            return new AuthResult.Failed(rejected.reason(), reasonToMessageKey(rejected.reason()));
        }

        CredentialValidator.ValidationOutcome.Verified verified =
                (CredentialValidator.ValidationOutcome.Verified) outcome;
        User user = verified.user();

        // 4. Reset lockout counters on success
        resetFailedAttempts(user);

        // 5. Step-up path — issue pending-auth token instead of access token
        if (verified.requiresSecondFactor()) {
            String pendingToken = jwtService.generatePendingAuthToken(user.getEmail());
            Instant expiry = Instant.now().plus(Duration.ofMinutes(5));
            return new AuthResult.TwoFactorRequired(
                    pendingToken,
                    user.getEmail(),
                    EnumSet.of(TwoFactorMethod.TOTP),
                    expiry
            );
        }

        // 6. Full success path — issue tokens + track session + audit
        String accessToken = jwtService.generateToken(
                user.getEmail(),
                user.getRole() != null ? user.getRole().name() : "UNCONFIRMED",
                user.getTokenVersion() != null ? user.getTokenVersion() : 0
        );
        String refreshTokenStr = issueRefreshToken(user);
        Instant accessExpiry = Instant.now().plusMillis(jwtService.getAccessExpirationMs());

        trackLoginSession(user, credential, verified.method());

        AuthResponse response = buildAuthResponse(user, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                refreshTokenStr,
                accessExpiry,
                verified.method(),
                response
        );
    }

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
        // Rotation — revoke old, issue new
        rt.setRevoked(true);
        refreshTokenRepository.save(rt);

        User user = rt.getUser();
        String accessToken = jwtService.generateToken(
                user.getEmail(),
                user.getRole() != null ? user.getRole().name() : "UNCONFIRMED",
                user.getTokenVersion() != null ? user.getTokenVersion() : 0
        );
        String newRefresh = issueRefreshToken(user);
        Instant accessExpiry = Instant.now().plusMillis(jwtService.getAccessExpirationMs());

        log.info("TOKEN REFRESHED for {} (userId={})", user.getEmail(), user.getId());
        AuthResponse response = buildAuthResponse(user, accessToken, newRefresh);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                newRefresh,
                accessExpiry,
                AuthMethod.PASSWORD, // refresh re-asserts the prior method; closest analog is password
                response
        );
    }

    @Override
    @Transactional
    public void logout(String refreshToken, AuthContext context) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.revokeByToken(refreshToken);
            log.info("Refresh token revoked on logout");
        }
    }

    // ─── Internal pipeline helpers ──────────────────────────────

    private Optional<User> resolveLockoutTarget(AuthCredential credential) {
        // Only password logins participate in lockout — OAuth/WebAuthn have
        // their own anti-abuse properties (provider rate-limits, public key
        // binding), and TOTP step-up already requires a valid pending-auth
        // token. Looking up by email prior to TOTP verification would also
        // re-introduce enumeration risk on the 2FA endpoint.
        if (credential instanceof PasswordCredential pc
                && pc.email() != null && !pc.email().isBlank()) {
            String normalisedEmail = pc.email().toLowerCase(Locale.ROOT).trim();
            return userRepository.findByEmail(normalisedEmail);
        }
        return Optional.empty();
    }

    private AuthResult.LockedOut checkLockout(User user) {
        LocalDateTime lockedUntil = user.getLockedUntil();
        if (lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now())) {
            int attempts = user.getFailedLoginAttempts() != null ? user.getFailedLoginAttempts() : 0;
            Instant retryAfter = lockedUntil.atZone(ZoneId.systemDefault()).toInstant();
            return new AuthResult.LockedOut(retryAfter, attempts);
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private CredentialValidator.ValidationOutcome dispatch(AuthCredential credential) {
        CredentialValidator validator = registry.get(credential.getClass());
        if (validator == null) {
            log.error("No validator registered for credential class {}", credential.getClass().getName());
            return new CredentialValidator.ValidationOutcome.Rejected(
                    AuthFailureReason.AUTH_METHOD_UNAVAILABLE);
        }
        return validator.validate(credential);
    }

    private void engageLockoutAfterFailure(User user, AuthContext context) {
        int attempts = (user.getFailedLoginAttempts() != null ? user.getFailedLoginAttempts() : 0) + 1;
        user.setFailedLoginAttempts(attempts);

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            LocalDateTime lockUntil = LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES);
            user.setLockedUntil(lockUntil);
            userRepository.save(user);
            log.warn("ACCOUNT LOCKED: {} after {} failed attempts", user.getEmail(), attempts);
            if (mailEnabled) {
                try {
                    emailService.sendAccountLockedEmail(
                            user.getEmail(), user.getFirstName(), LOCKOUT_MINUTES);
                } catch (Exception e) {
                    log.error("Failed to send lockout email to {}", user.getEmail(), e);
                }
            }
            return;
        }
        userRepository.save(user);
    }

    private void resetFailedAttempts(User user) {
        if (user.getFailedLoginAttempts() != null && user.getFailedLoginAttempts() > 0) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }
    }

    private String issueRefreshToken(User user) {
        String tokenStr = jwtService.generateRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(tokenStr)
                .user(user)
                .expiresAt(LocalDateTime.now().plusSeconds(jwtService.getRefreshExpirationMs() / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return tokenStr;
    }

    private void trackLoginSession(User user, AuthCredential credential, AuthMethod method) {
        try {
            loginTrackingService.trackFacadeLogin(user, credential.context(), method);
        } catch (Exception e) {
            // Tracking failure must not block the user from logging in.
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

    // Suppress unused-private warnings for records imported only for sealed exhaustiveness.
    @SuppressWarnings("unused")
    private static void _exhaustivenessHint(AuthCredential c) {
        switch (c) {
            case PasswordCredential __ -> {}
            case OAuthCredential __ -> {}
            case com.dtached.auth.facade.WebAuthnCredential __ -> {}
            case TotpStepUpCredential __ -> {}
        }
    }
}
