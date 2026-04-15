package com.dtached.controller;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthResultHttpMapper;
import com.dtached.auth.facade.AuthenticationFacade;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.dto.AuthResponse;
import com.dtached.dto.request.WebAuthnFinishAuthenticationRequest;
import com.dtached.dto.request.WebAuthnFinishRegistrationRequest;
import com.dtached.service.WebAuthnService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/passkey")
@RequiredArgsConstructor
@Slf4j
public class WebAuthnController {

    private final WebAuthnService webAuthnService;
    private final AuthenticationFacade authenticationFacade;
    private final AuthResultHttpMapper responseMapper;

    // ── Registration (authenticated user adds a passkey) ──

    @PostMapping("/register/begin")
    public ResponseEntity<Map<String, Object>> beginRegistration(Authentication authentication) {
        return ResponseEntity.ok(webAuthnService.beginRegistration(authentication.getName()));
    }

    @PostMapping("/register/finish")
    public ResponseEntity<Map<String, Object>> finishRegistration(
            Authentication authentication,
            @Valid @RequestBody WebAuthnFinishRegistrationRequest request
    ) {
        boolean success = webAuthnService.finishRegistration(
                authentication.getName(), request.getResponseJson(), request.getDisplayName());
        return ResponseEntity.ok(Map.of("success", success));
    }

    // ── Authentication (unauthenticated — passkey login) ──

    @PostMapping("/login/begin")
    public ResponseEntity<Map<String, Object>> beginAuthentication() {
        return ResponseEntity.ok(webAuthnService.beginAuthentication());
    }

    /**
     * Passkey login finish — delegates to the AuthenticationFacade so the
     * refresh token, lockout bookkeeping, and login-session tracking
     * pipeline are identical to password/OAuth logins.
     *
     * <p>The client sends:
     * <ul>
     *   <li>{@code challengeId} — the opaque id returned by {@code /login/begin}</li>
     *   <li>{@code responseJson} — the full {@code PublicKeyCredential}
     *       from {@code navigator.credentials.get()}, JSON-serialized.
     *       NOT an ad-hoc shape — this is the standard WebAuthn wire
     *       format so Yubico can verify it directly.</li>
     * </ul>
     *
     * <p>Client-supplied {@code signCount} is no longer accepted —
     * the authenticator-signed count inside {@code authenticatorData}
     * is the only trusted source.
     */
    @PostMapping("/login/finish")
    public ResponseEntity<AuthResponse> finishAuthentication(
            @Valid @RequestBody WebAuthnFinishAuthenticationRequest request,
            jakarta.servlet.http.HttpServletRequest httpRequest
    ) {
        return responseMapper.toResponseAcceptedForStepUp(
                authenticationFacade.authenticate(new WebAuthnCredential(
                        request.getChallengeId(), request.getResponseJson(),
                        AuthContext.fromHttp(httpRequest))));
    }

    // ── Management (authenticated user manages passkeys) ──

    @GetMapping("/list")
    public ResponseEntity<List<Map<String, Object>>> listCredentials(Authentication authentication) {
        return ResponseEntity.ok(webAuthnService.listCredentials(authentication.getName()));
    }

    @DeleteMapping("/{credentialId}")
    public ResponseEntity<Map<String, Object>> deleteCredential(
            Authentication authentication,
            @PathVariable Long credentialId
    ) {
        webAuthnService.deleteCredential(authentication.getName(), credentialId);
        return ResponseEntity.ok(Map.of("success", true));
    }
}
