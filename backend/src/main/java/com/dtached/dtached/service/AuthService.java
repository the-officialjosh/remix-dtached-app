package com.dtached.dtached.service;

import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.dto.LoginRequest;
import com.dtached.dtached.dto.RegisterRequest;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.UserRole;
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
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase(Locale.ROOT).trim();

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered");
        }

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

        String token = jwtService.generateToken(user.getEmail(), user.getRole() != null ? user.getRole().name() : "UNCONFIRMED");

        return buildResponse(user, token);
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().toLowerCase(Locale.ROOT).trim();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadCredentialsException("Account is deactivated");
        }

        // If 2FA is enabled, don't issue JWT yet — require TOTP verification
        if (Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            return AuthResponse.builder()
                    .email(user.getEmail())
                    .requires2fa(true)
                    .build();
        }

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName);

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

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustResetPassword(false);
        userRepository.save(user);

        log.info("🔑 FORCE PASSWORD RESET completed for {}", email);

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName);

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

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        emailService.sendPasswordChangedEmail(user.getEmail(), user.getFirstName());

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName);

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
        String token = jwtService.generateToken(user.getEmail(), roleName);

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

        String token = jwtService.generateToken(user.getEmail(), role.name());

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
        userRepository.save(user);

        emailService.sendPasswordChangedEmail(user.getEmail(), user.getFirstName());
    }

    private AuthResponse buildResponse(User user, String token) {
        return AuthResponse.builder()
                .token(token)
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
                .build();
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
        String token = jwtService.generateToken(user.getEmail(), roleName);

        return buildResponse(user, token);
    }
}
