package com.dtached.controller;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthResultHttpMapper;
import com.dtached.auth.facade.AuthenticationFacade;
import com.dtached.auth.facade.OAuthCredential;
import com.dtached.auth.facade.OAuthProvider;
import com.dtached.auth.facade.PasswordCredential;
import com.dtached.auth.facade.TotpStepUpCredential;
import com.dtached.dto.AuthResponse;
import com.dtached.dto.ChangePasswordRequest;
import com.dtached.dto.LoginRequest;
import com.dtached.dto.RegisterRequest;
import com.dtached.dto.TotpAuthenticateRequest;
import com.dtached.service.AuthService;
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
    private final AuthenticationFacade authenticationFacade;
    private final AuthResultHttpMapper responseMapper;
    private final com.dtached.service.LoginTrackingService loginTrackingService;
    private final com.dtached.repository.UserRepository userRepository;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              jakarta.servlet.http.HttpServletRequest httpRequest) {
        return responseMapper.toResponse(authenticationFacade.authenticate(
                new PasswordCredential(request.getEmail(), request.getPassword(),
                        AuthContext.fromHttp(httpRequest))));
    }

    @PostMapping("/2fa/authenticate")
    public ResponseEntity<AuthResponse> authenticate2fa(@Valid @RequestBody TotpAuthenticateRequest body,
                                                        jakarta.servlet.http.HttpServletRequest httpRequest) {
        return responseMapper.toResponse(authenticationFacade.authenticate(
                new TotpStepUpCredential(body.getPendingAuthToken(), body.getCode(),
                        AuthContext.fromHttp(httpRequest))));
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

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(@RequestBody(required = false) Map<String, String> body,
                                                      jakarta.servlet.http.HttpServletRequest httpRequest) {
        String refreshToken = body != null ? body.get("refreshToken") : null;
        authenticationFacade.logout(refreshToken, AuthContext.fromHttp(httpRequest));
        return ResponseEntity.ok(Map.of("message", "Logged out"));
    }

    @PostMapping("/revoke-sessions")
    public ResponseEntity<Map<String, String>> revokeSessions(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authService.revokeAllSessions(authentication.getName());
        return ResponseEntity.ok(Map.of("message", "All sessions have been revoked. Please log in again."));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@RequestBody Map<String, String> body,
                                                     jakarta.servlet.http.HttpServletRequest httpRequest) {
        String refreshToken = body.get("refreshToken");
        if (refreshToken == null || refreshToken.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return responseMapper.toResponse(
                authenticationFacade.refresh(refreshToken, AuthContext.fromHttp(httpRequest)));
    }

    // ── OAuth2 Social Login ──────────────────────────────────────

    @PostMapping("/oauth/google")
    public ResponseEntity<AuthResponse> googleLogin(@RequestBody com.dtached.dto.OAuthRequest request,
                                                    jakarta.servlet.http.HttpServletRequest httpRequest) {
        if (request.getIdToken() == null || request.getIdToken().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return responseMapper.toResponse(authenticationFacade.authenticate(
                new OAuthCredential(OAuthProvider.GOOGLE, request.getIdToken(),
                        AuthContext.fromHttp(httpRequest))));
    }

    // ── Active Sessions ──────────────────────────────────────────

    @GetMapping("/sessions")
    public ResponseEntity<?> getActiveSessions(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        var user = userRepository.findByEmail(authentication.getName()).orElse(null);
        if (user == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        var sessions = loginTrackingService.getRecentSessions(user);
        var result = sessions.stream().map(s -> Map.of(
                "id", s.getId(),
                "ipAddress", s.getIpAddress() != null ? s.getIpAddress() : "Unknown",
                "deviceLabel", s.getDeviceLabel() != null ? s.getDeviceLabel() : "Unknown Device",
                "createdAt", s.getCreatedAt() != null ? s.getCreatedAt().toString() : ""
        )).toList();
        return ResponseEntity.ok(result);
    }
}
