package com.dtached.auth.application.service;

import com.dtached.auth.api.response.AuthResponse;
import com.dtached.auth.api.request.RegisterRequest;
import com.dtached.auth.domain.event.EmailVerified;
import com.dtached.auth.domain.event.PasswordChangeSource;
import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.auth.domain.event.PasswordResetRequested;
import com.dtached.auth.domain.exception.EmailAlreadyVerifiedException;
import com.dtached.auth.infrastructure.security.InvalidTokenException;
import com.dtached.auth.infrastructure.security.TokenExpiredException;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.domain.entity.LoginSession;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.port.EmailPort;
import com.dtached.player.application.service.PlayerCrudService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import com.dtached.auth.api.controller.AuthController;

/**
 * User-lifecycle operations outside the facade's credential-dispatch contract.
 *
 * <p>Registration, email confirmation, role selection, password-reset flow,
 * and session revocation live here — the authentication flows (login,
 * oauth/google, passkey, 2FA) have been migrated to
 * {@link com.dtached.auth.application.facade.AuthenticationFacade}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final DtachedJwtEncoder jwtEncoder;
    private final EmailPort emailPort;
    private final LoginTrackingService loginTrackingService;
    private final ApplicationEventPublisher eventPublisher;
    private final PlayerCrudService playerCrudService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase(Locale.ROOT).trim();

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        // Enforce password strength
        com.dtached.auth.infrastructure.password.PasswordValidator.requireStrong(request.getPassword());

        // Generate confirmation token
        String confirmToken = UUID.randomUUID().toString().replace("-", "");

        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .role(null)  // Role selected post-login
                .emailConfirmed(!mailEnabled)  // Auto-confirm only when mail is disabled
                .confirmationToken(mailEnabled ? confirmToken : null)
                .confirmationExpiresAt(mailEnabled ? LocalDateTime.now().plusHours(24) : null)
                .userTag(com.dtached.shared.util.TagGenerator.generate())
                .build();

        user = userRepository.save(user);

        if (mailEnabled) {
            emailPort.sendConfirmationEmail(email, user.getFirstName(), confirmToken);
            log.info("Confirmation email sent to {}", email);
        } else {
            log.info("AUTO-CONFIRMED registration for {} (mail disabled)", email);
        }

        String token = jwtEncoder.issueAccessToken(user);

        return buildResponse(user, token);
    }

    /**
     * Force-reset password for admin-provisioned accounts on first login.
     */
    @Transactional
    public AuthResponse forceResetPassword(String email, String newPassword) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

        if (!Boolean.TRUE.equals(user.getMustResetPassword())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Password reset not required for this account");
        }

        // PasswordValidator.requireStrong is the single source of truth for
        // password-length and complexity policy; don't duplicate it here.
        com.dtached.auth.infrastructure.password.PasswordValidator.requireStrong(newPassword);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustResetPassword(false);
        invalidateUserSessions(user);
        userRepository.save(user);

        log.info("FORCE PASSWORD RESET completed for userId={}", user.getId());

        eventPublisher.publishEvent(
                PasswordChanged.of(user.getId(), user.getEmail(), user.getFirstName(), PasswordChangeSource.FORCE_RESET));

        String token = jwtEncoder.issueAccessToken(user);

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse changePassword(String email, String currentPassword, String newPassword) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

        if (currentPassword == null || currentPassword.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is required");
        }
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BadCredentialsException("Current password is incorrect");
        }
        // PasswordValidator.requireStrong is the single source of truth for
        // password-length and complexity policy; don't duplicate it here.
        com.dtached.auth.infrastructure.password.PasswordValidator.requireStrong(newPassword);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        invalidateUserSessions(user);
        userRepository.save(user);

        eventPublisher.publishEvent(
                PasswordChanged.of(user.getId(), user.getEmail(), user.getFirstName(), PasswordChangeSource.CHANGE_PASSWORD));

        String token = jwtEncoder.issueAccessToken(user);

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse confirmEmail(String confirmToken) {
        User user = userRepository.findByConfirmationToken(confirmToken)
                .orElseThrow(() -> new InvalidTokenException("Invalid confirmation token"));

        if (user.getConfirmationExpiresAt().isBefore(LocalDateTime.now())) {
            throw new TokenExpiredException("Confirmation token has expired");
        }

        user.setEmailConfirmed(true);
        user.setConfirmationToken(null);
        user.setConfirmationExpiresAt(null);
        userRepository.save(user);

        eventPublisher.publishEvent(
                EmailVerified.of(user.getId(), user.getEmail(), user.getFirstName()));

        String token = jwtEncoder.issueAccessToken(user);

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse selectRole(String email, String roleStr) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

        if (user.getRole() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Role already selected");
        }

        UserRole role;
        try {
            role = UserRole.valueOf(roleStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role: " + roleStr);
        }

        if (role == UserRole.ADMIN || role == UserRole.STAFF
                || role == UserRole.COACH || role == UserRole.TEAM_MANAGER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot self-select " + role
                            + ". Coach and team manager access requires application and admin approval.");
        }

        user.setRole(role);
        userRepository.save(user);

        if (role == UserRole.PLAYER) {
            playerCrudService.ensurePlayerForUser(user);
        }

        String token = jwtEncoder.issueAccessToken(user);

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse resendConfirmation(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

        if (Boolean.TRUE.equals(user.getEmailConfirmed())) {
            throw new EmailAlreadyVerifiedException("Email already confirmed");
        }

        String confirmToken = UUID.randomUUID().toString().replace("-", "");
        user.setConfirmationToken(confirmToken);
        user.setConfirmationExpiresAt(LocalDateTime.now().plusHours(24));
        userRepository.save(user);

        emailPort.sendConfirmationEmail(email, user.getFirstName(), confirmToken);
        log.info("Resent confirmation email to userId={}", user.getId());

        return buildResponse(user, null);
    }

    public AuthResponse getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

        return buildResponse(user, null);
    }

    /**
     * Request a password reset — generates a token and publishes
     * {@link PasswordResetRequested} for the email listener to handle.
     * Anti-enumeration: silently succeeds for unknown email addresses.
     */
    @Transactional
    public void requestPasswordReset(String email) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim()).orElse(null);
        if (user == null) {
            log.info("PASSWORD RESET requested for non-existent account: {}", email);
            return;
        }

        String resetToken = UUID.randomUUID().toString().replace("-", "");
        user.setPasswordResetToken(resetToken);
        user.setPasswordResetExpiresAt(LocalDateTime.now().plusHours(1));
        userRepository.save(user);

        eventPublisher.publishEvent(
                PasswordResetRequested.of(user.getId(), user.getEmail(), user.getFirstName(), resetToken));
        log.info("Password reset token issued for userId={}", user.getId());
    }

    /**
     * Reset password using a valid token.
     */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        // Matches the policy enforced by register / forceResetPassword / changePassword —
        // reset-via-token was the one public password path that bypassed it (#355 follow-up).
        com.dtached.auth.infrastructure.password.PasswordValidator.requireStrong(newPassword);

        User user = userRepository.findByPasswordResetToken(token)
                .orElseThrow(() -> new InvalidTokenException("Invalid reset token"));

        if (user.getPasswordResetExpiresAt().isBefore(LocalDateTime.now())) {
            throw new TokenExpiredException("Reset token has expired");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordResetToken(null);
        user.setPasswordResetExpiresAt(null);
        invalidateUserSessions(user);
        userRepository.save(user);

        eventPublisher.publishEvent(
                PasswordChanged.of(user.getId(), user.getEmail(), user.getFirstName(), PasswordChangeSource.SELF_RESET));
    }

    /**
     * Returns the recent login sessions for the authenticated user.
     * Replaces the direct userRepository + loginTrackingService block in
     * AuthController#getActiveSessions (Wave 3 controller-hygiene, #270).
     *
     * @throws UserNotFoundException if the user is not found (mapped to 404 by GlobalExceptionHandler).
     */
    public List<LoginSession> getActiveSessions(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        return loginTrackingService.getRecentSessions(user);
    }

    /**
     * Revoke all sessions — increments tokenVersion, invalidating all existing JWTs.
     */
    @Transactional
    public void revokeAllSessions(String email) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new UserNotFoundException("User not found: " + email));

        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUser(user);
        log.info("ALL SESSIONS REVOKED for userId={} (tokenVersion={})", user.getId(), user.getTokenVersion());
    }

    /**
     * Create and persist a refresh token for the given user.
     */
    private String createRefreshToken(User user) {
        String tokenStr = jwtEncoder.issueRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(tokenStr)
                .user(user)
                .expiresAt(LocalDateTime.now().plusSeconds(jwtEncoder.getRefreshExpirationMs() / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return tokenStr;
    }

    private void invalidateUserSessions(User user) {
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        refreshTokenRepository.revokeAllByUser(user);
    }

    private AuthResponse buildResponse(User user, String token) {
        String refreshTokenStr = (token != null) ? createRefreshToken(user) : null;
        return AuthResponse.builder()
                .token(token)
                .refreshToken(refreshTokenStr)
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

}
