package com.dtached.auth.api.controller;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.AuthResultHttpMapper;
import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.api.response.AuthResponse;
import com.dtached.auth.api.request.ChangePasswordRequest;
import com.dtached.auth.api.request.LoginRequest;
import com.dtached.auth.api.request.RegisterRequest;
import com.dtached.auth.api.request.TotpAuthenticateRequest;
import com.dtached.auth.api.request.ForceResetPasswordRequest;
import com.dtached.auth.api.request.ForgotPasswordRequest;
import com.dtached.auth.api.request.LinkOAuthRequest;
import com.dtached.auth.api.request.LogoutRequest;
import com.dtached.auth.api.request.RefreshTokenRequest;
import com.dtached.auth.api.request.ResetPasswordRequest;
import com.dtached.auth.api.request.SelectRoleRequest;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.application.service.AuthService;
import com.dtached.auth.application.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final AuthenticationFacade authenticationFacade;
    private final AuthResultHttpMapper responseMapper;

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
            @Valid @RequestBody SelectRoleRequest request
    ) {
        return ResponseEntity.ok(authService.selectRole(authentication.getName(), request.getRole()));
    }

    /**
     * Resend the email-confirmation token for the currently authenticated user.
     * No request body — the target email is derived from the JWT principal
     * ({@code Authentication.getName()}), so a typed DTO + {@code @Valid} is not
     * applicable here.
     */
    @PostMapping("/resend-confirmation")
    public ResponseEntity<AuthResponse> resendConfirmation(Authentication authentication) {
        return ResponseEntity.ok(authService.resendConfirmation(authentication.getName()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.requestPasswordReset(request.getEmail());
        return ResponseEntity.ok(Map.of("message", "If an account exists, a reset link has been sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.getToken(), request.getPassword());
        return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
    }

    @PostMapping("/force-reset-password")
    public ResponseEntity<AuthResponse> forceResetPassword(
            Authentication authentication,
            @Valid @RequestBody ForceResetPasswordRequest request
    ) {
        return ResponseEntity.ok(authService.forceResetPassword(authentication.getName(), request.getNewPassword()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<AuthResponse> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest body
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
    public ResponseEntity<Map<String, String>> logout(@RequestBody(required = false) LogoutRequest request,
                                                      jakarta.servlet.http.HttpServletRequest httpRequest) {
        String refreshToken = request != null ? request.getRefreshToken() : null;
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
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request,
                                                     jakarta.servlet.http.HttpServletRequest httpRequest) {
        return responseMapper.toResponse(
                authenticationFacade.refresh(request.getRefreshToken(), AuthContext.fromHttp(httpRequest)));
    }

    // ── OAuth2 Social Login ──────────────────────────────────────

    @PostMapping("/oauth/google")
    public ResponseEntity<AuthResponse> googleLogin(@RequestBody com.dtached.auth.api.request.OAuthRequest request,
                                                    jakarta.servlet.http.HttpServletRequest httpRequest) {
        if (request.getIdToken() == null || request.getIdToken().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return responseMapper.toResponse(authenticationFacade.authenticate(
                new OAuthCredential(OAuthProvider.GOOGLE, request.getIdToken(),
                        null, null, AuthContext.fromHttp(httpRequest))));
    }

    @PostMapping("/oauth/apple")
    public ResponseEntity<AuthResponse> appleLogin(@RequestBody com.dtached.auth.api.request.OAuthRequest request,
                                                   jakarta.servlet.http.HttpServletRequest httpRequest) {
        if (request.getIdToken() == null || request.getIdToken().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return responseMapper.toResponse(authenticationFacade.authenticate(
                new OAuthCredential(OAuthProvider.APPLE, request.getIdToken(),
                        request.getFirstName(), request.getLastName(), AuthContext.fromHttp(httpRequest))));
    }

    // ── OAuth Account Linking ────────────────────────────────────

    /**
     * Link an OAuth provider account to the currently authenticated user.
     *
     * <p>The client obtains a fresh provider token via the OAuth popup and
     * POSTs it here. The facade verifies the token, confirms the email matches,
     * and writes the provider subject onto the current user record.
     *
     * <p>The {@code provider} field defaults to {@code GOOGLE} when absent for
     * backward compatibility with older frontends. Apple linking sets
     * {@code provider: "APPLE"} and may include {@code firstName}/{@code lastName}
     * from Apple's one-time name payload.
     *
     * <p>See issue #408 / #574.
     */
    @PostMapping("/link-oauth")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> linkOAuth(
            Authentication authentication,
            @Valid @RequestBody LinkOAuthRequest request
    ) {
        User currentUser = userService.findByEmail(authentication.getName());
        AuthResult result = authenticationFacade.linkOAuth(
                currentUser,
                request.getIdToken(),
                request.getProvider(),
                request.getFirstName(),
                request.getLastName());
        return switch (result) {
            case AuthResult.Authenticated a -> ResponseEntity.ok(a.response());
            case AuthResult.Failed f -> mapLinkOAuthFailure(f);
            case AuthResult.TwoFactorRequired ignored ->
                    throw new IllegalStateException("linkOAuth must not return TwoFactorRequired");
            case AuthResult.LockedOut ignored ->
                    throw new IllegalStateException("linkOAuth must not return LockedOut");
        };
    }

    /**
     * Maps a {@link AuthResult.Failed} from {@code linkOAuth} to the appropriate HTTP response.
     *
     * <ul>
     *   <li>{@link AuthFailureReason#OAUTH_LINK_EMAIL_MISMATCH} → 400 Bad Request</li>
     *   <li>{@link AuthFailureReason#OAUTH_LINK_SUBJECT_CONFLICT} → 409 Conflict</li>
     *   <li>{@link AuthFailureReason#OAUTH_LINK_ANOTHER_PROVIDER_BOUND} → 409 Conflict</li>
     *   <li>all other failures → 401 Unauthorized (via BadCredentialsException)</li>
     * </ul>
     */
    private ResponseEntity<?> mapLinkOAuthFailure(AuthResult.Failed f) {
        return switch (f.reason()) {
            case OAUTH_LINK_EMAIL_MISMATCH ->
                    ResponseEntity.badRequest()
                            .body(Map.of("error", f.userMessageKey(),
                                    "reason", AuthFailureReason.OAUTH_LINK_EMAIL_MISMATCH.name()));
            case OAUTH_LINK_SUBJECT_CONFLICT ->
                    ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", f.userMessageKey(),
                                    "reason", AuthFailureReason.OAUTH_LINK_SUBJECT_CONFLICT.name()));
            case OAUTH_LINK_ANOTHER_PROVIDER_BOUND ->
                    ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("error", f.userMessageKey(),
                                    "reason", AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND.name()));
            default -> throw new BadCredentialsException(f.userMessageKey());
        };
    }

    // ── Active Sessions ──────────────────────────────────────────

    @GetMapping("/sessions")
    public ResponseEntity<?> getActiveSessions(Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        var sessions = authService.getActiveSessions(authentication.getName());
        var result = sessions.stream().map(s -> Map.of(
                "id", s.getId(),
                "ipAddress", s.getIpAddress() != null ? s.getIpAddress() : "Unknown",
                "deviceLabel", s.getDeviceLabel() != null ? s.getDeviceLabel() : "Unknown Device",
                "createdAt", s.getCreatedAt() != null ? s.getCreatedAt().toString() : ""
        )).toList();
        return ResponseEntity.ok(result);
    }
}
