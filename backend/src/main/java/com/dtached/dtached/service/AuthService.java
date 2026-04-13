package com.dtached.dtached.service;

import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.dto.LoginRequest;
import com.dtached.dtached.dto.RegisterRequest;
import com.dtached.dtached.model.RefreshToken;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.RefreshTokenRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase(Locale.ROOT).trim();

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered");
        }

        // Enforce password strength
        com.dtached.dtached.util.PasswordValidator.requireStrong(request.getPassword());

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
                .userTag(com.dtached.dtached.util.TagGenerator.generate())
                .build();

        user = userRepository.save(user);

        if (mailEnabled) {
            emailService.sendConfirmationEmail(email, user.getFirstName(), confirmToken);
            log.info("📧 Confirmation email sent to {}", email);
        } else {
            log.info("📧 AUTO-CONFIRMED registration for {} (mail disabled)", email);
        }

        String token = jwtService.generateToken(user.getEmail(),
                user.getRole() != null ? user.getRole().name() : "UNCONFIRMED",
                user.getTokenVersion());

        return buildResponse(user, token);
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().toLowerCase(Locale.ROOT).trim();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        // Check account lockout
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now())) {
            long minutesLeft = ChronoUnit.MINUTES.between(LocalDateTime.now(), user.getLockedUntil()) + 1;
            throw new BadCredentialsException(
                    "Account is locked. Try again in " + minutesLeft + " minute(s).");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            // Increment failed attempts
            int attempts = (user.getFailedLoginAttempts() != null ? user.getFailedLoginAttempts() : 0) + 1;
            user.setFailedLoginAttempts(attempts);

            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
                userRepository.save(user);
                log.warn("🔒 ACCOUNT LOCKED: {} after {} failed attempts", email, attempts);
                emailService.sendAccountLockedEmail(email, user.getFirstName(), LOCKOUT_MINUTES);
                throw new BadCredentialsException(
                        "Account locked for " + LOCKOUT_MINUTES + " minutes after too many failed attempts.");
            }

            userRepository.save(user);
            throw new BadCredentialsException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadCredentialsException("Account is deactivated");
        }

        // Reset failed attempts on successful login
        if (user.getFailedLoginAttempts() != null && user.getFailedLoginAttempts() > 0) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        }

        // If 2FA is enabled, don't issue JWT yet — require TOTP verification
        if (Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            userRepository.save(user);
            return AuthResponse.builder()
                    .email(user.getEmail())
                    .requires2fa(true)
                    .build();
        }

        userRepository.save(user);
        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        return buildResponse(user, token);
    }

    /**
     * Force-reset password for admin-provisioned accounts on first login.
     */
    @Transactional
    public AuthResponse forceResetPassword(String email, String newPassword) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!Boolean.TRUE.equals(user.getMustResetPassword())) {
            throw new IllegalStateException("Password reset not required for this account");
        }

        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }
        com.dtached.dtached.util.PasswordValidator.requireStrong(newPassword);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustResetPassword(false);
        invalidateUserSessions(user);
        userRepository.save(user);

        log.info("🔑 FORCE PASSWORD RESET completed for {}", email);

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse changePassword(String email, String currentPassword, String newPassword) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (currentPassword == null || currentPassword.isBlank()) {
            throw new IllegalArgumentException("Current password is required");
        }
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BadCredentialsException("Current password is incorrect");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters");
        }
        com.dtached.dtached.util.PasswordValidator.requireStrong(newPassword);

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        invalidateUserSessions(user);
        userRepository.save(user);

        emailService.sendPasswordChangedEmail(user.getEmail(), user.getFirstName());

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse confirmEmail(String confirmToken) {
        User user = userRepository.findByConfirmationToken(confirmToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid confirmation token"));

        if (user.getConfirmationExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Confirmation token has expired");
        }

        user.setEmailConfirmed(true);
        user.setConfirmationToken(null);
        user.setConfirmationExpiresAt(null);
        userRepository.save(user);

        // Send welcome email
        emailService.sendWelcomeEmail(user.getEmail(), user.getFirstName(), null);

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse selectRole(String email, String roleStr) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (user.getRole() != null) {
            throw new IllegalArgumentException("Role already selected");
        }

        UserRole role;
        try {
            role = UserRole.valueOf(roleStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role: " + roleStr);
        }

        if (role == UserRole.ADMIN || role == UserRole.STAFF
                || role == UserRole.COACH || role == UserRole.TEAM_MANAGER) {
            throw new IllegalArgumentException(
                    "Cannot self-select " + role + ". Coach and team manager access requires application and admin approval.");
        }

        user.setRole(role);
        userRepository.save(user);

        String token = jwtService.generateToken(user.getEmail(), role.name(), user.getTokenVersion());

        return buildResponse(user, token);
    }

    @Transactional
    public AuthResponse resendConfirmation(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (Boolean.TRUE.equals(user.getEmailConfirmed())) {
            throw new IllegalArgumentException("Email already confirmed");
        }

        String confirmToken = UUID.randomUUID().toString().replace("-", "");
        user.setConfirmationToken(confirmToken);
        user.setConfirmationExpiresAt(LocalDateTime.now().plusHours(24));
        userRepository.save(user);

        emailService.sendConfirmationEmail(email, user.getFirstName(), confirmToken);
        log.info("📧 Resent confirmation email to {}", email);

        return buildResponse(user, null);
    }

    public AuthResponse getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return buildResponse(user, null);
    }

    /**
     * Request a password reset — generates a token and logs the link.
     */
    @Transactional
    public void requestPasswordReset(String email) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim()).orElse(null);
        if (user == null) {
            log.info("🔑 PASSWORD RESET requested for non-existent account: {}", email);
            return;
        }

        String resetToken = UUID.randomUUID().toString().replace("-", "");
        user.setPasswordResetToken(resetToken);
        user.setPasswordResetExpiresAt(LocalDateTime.now().plusHours(1));
        userRepository.save(user);

        emailService.sendPasswordResetEmail(email, user.getFirstName(), resetToken);
        log.info("🔑 Password reset email sent to {}", email);
    }

    /**
     * Reset password using a valid token.
     */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = userRepository.findByPasswordResetToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Invalid reset token"));

        if (user.getPasswordResetExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Reset token has expired");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordResetToken(null);
        user.setPasswordResetExpiresAt(null);
        invalidateUserSessions(user);
        userRepository.save(user);

        emailService.sendPasswordChangedEmail(user.getEmail(), user.getFirstName());
    }

    /**
     * Logout — revoke the specific refresh token used in this session.
     */
    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.revokeByToken(refreshToken);
            log.info("Refresh token revoked on logout");
        }
    }

    /**
     * Revoke all sessions — increments tokenVersion, invalidating all existing JWTs.
     */
    @Transactional
    public void revokeAllSessions(String email) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1);
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUser(user);
        log.info("🔐 ALL SESSIONS REVOKED for {} (tokenVersion={})", email, user.getTokenVersion());
    }

    /**
     * Create and persist a refresh token for the given user.
     */
    private String createRefreshToken(User user) {
        String tokenStr = jwtService.generateRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(tokenStr)
                .user(user)
                .expiresAt(LocalDateTime.now().plusSeconds(jwtService.getRefreshExpirationMs() / 1000))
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
                .build();
    }

    /**
     * Refresh access token using a valid refresh token.
     * Implements token rotation: old refresh token is revoked, new one issued.
     */
    @Transactional
    public AuthResponse refreshAccessToken(String refreshTokenStr) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(refreshTokenStr)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        if (!refreshToken.isUsable()) {
            throw new BadCredentialsException("Refresh token is expired or revoked");
        }

        // Revoke old refresh token (rotation)
        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);

        User user = refreshToken.getUser();
        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String newAccessToken = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        log.info("🔄 TOKEN REFRESHED for {} (userId={})", user.getEmail(), user.getId());
        return buildResponse(user, newAccessToken);
    }

    /**
     * Complete login for users with 2FA enabled. Called after password was already verified.
     */
    public AuthResponse verify2faLogin(String email, String totpCode) {
        User user = userRepository.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .orElseThrow(() -> new BadCredentialsException("User not found"));

        if (!Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            throw new IllegalStateException("2FA is not enabled for this account");
        }

        // TotpService injected to verify the code
        // We delegate TOTP verification to the controller/caller level
        // so AuthService stays independent of TotpService
        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName, user.getTokenVersion());

        return buildResponse(user, token);
    }
}
