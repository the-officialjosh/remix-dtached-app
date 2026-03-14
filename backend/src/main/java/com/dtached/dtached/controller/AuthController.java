package com.dtached.dtached.controller;

import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.dto.ChangePasswordRequest;
import com.dtached.dtached.dto.LoginRequest;
import com.dtached.dtached.dto.RegisterRequest;
import com.dtached.dtached.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final com.dtached.dtached.service.TotpService totpService;
    private final com.dtached.dtached.service.OAuthService oAuthService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/2fa/authenticate")
    public ResponseEntity<AuthResponse> authenticate2fa(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        String code = body.get("code");
        if (email == null || code == null || code.length() != 6) {
            throw new IllegalArgumentException("Email and 6-digit code required");
        }
        if (!totpService.verifyLoginCode(email, code)) {
            throw new org.springframework.security.authentication.BadCredentialsException("Invalid 2FA code");
        }
        return ResponseEntity.ok(authService.verify2faLogin(email, code));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthResponse> getCurrentUser(Authentication authentication) {
        return ResponseEntity.ok(authService.getCurrentUser(authentication.getName()));
    }

    @GetMapping("/confirm")
    public ResponseEntity<AuthResponse> confirmEmail(@RequestParam String token) {
        return ResponseEntity.ok(authService.confirmEmail(token));
    }

    @PostMapping("/select-role")
    public ResponseEntity<AuthResponse> selectRole(
            Authentication authentication,
            @RequestBody Map<String, String> body
    ) {
        String role = body.get("role");
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Role is required");
        }
        return ResponseEntity.ok(authService.selectRole(authentication.getName(), role));
    }

    @PostMapping("/resend-confirmation")
    public ResponseEntity<AuthResponse> resendConfirmation(Authentication authentication) {
        return ResponseEntity.ok(authService.resendConfirmation(authentication.getName()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@RequestBody Map<String, String> body) {
        String email = body.get("email");
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        authService.requestPasswordReset(email);
        return ResponseEntity.ok(Map.of("message", "If an account exists, a reset link has been sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@RequestBody Map<String, String> body) {
        String token = body.get("token");
        String password = body.get("password");
        if (token == null || password == null || password.length() < 8) {
            throw new IllegalArgumentException("Valid token and password (min 8 chars) required");
        }
        authService.resetPassword(token, password);
        return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
    }

    @PostMapping("/force-reset-password")
    public ResponseEntity<AuthResponse> forceResetPassword(
            Authentication authentication,
            @RequestBody Map<String, String> body
    ) {
        String newPassword = body.get("newPassword");
        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters");
        }
        return ResponseEntity.ok(authService.forceResetPassword(authentication.getName(), newPassword));
    }

    @PostMapping("/change-password")
    public ResponseEntity<AuthResponse> changePassword(
            Authentication authentication,
            @RequestBody ChangePasswordRequest body
    ) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(authService.changePassword(
                authentication.getName(),
                body.getCurrentPassword(),
                body.getNewPassword()
        ));
    }

    @PostMapping("/revoke-sessions")
    public ResponseEntity<Map<String, String>> revokeSessions(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authService.revokeAllSessions(authentication.getName());
        return ResponseEntity.ok(Map.of("message", "All sessions have been revoked. Please log in again."));
    }

    // ── OAuth2 Social Login ──────────────────────────────────────

    @PostMapping("/oauth/google")
    public ResponseEntity<AuthResponse> googleLogin(@RequestBody com.dtached.dtached.dto.OAuthRequest request) {
        if (request.getIdToken() == null || request.getIdToken().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(oAuthService.loginWithGoogle(request.getIdToken()));
    }
}
