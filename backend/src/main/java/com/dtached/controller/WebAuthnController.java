package com.dtached.controller;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthResultHttpMapper;
import com.dtached.auth.facade.AuthenticationFacade;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.dto.AuthResponse;
import com.dtached.service.WebAuthnService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/passkey")
@RequiredArgsConstructor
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
            @RequestBody Map<String, Object> credential
    ) {
        boolean success = webAuthnService.finishRegistration(authentication.getName(), credential);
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
     */
    @PostMapping("/login/finish")
    public ResponseEntity<AuthResponse> finishAuthentication(
            @RequestBody Map<String, Object> assertion,
            jakarta.servlet.http.HttpServletRequest httpRequest
    ) {
        String credentialId = (String) assertion.get("id");
        String challenge = (String) assertion.get("challenge");
        Long signCount = null;
        Object signCountObj = assertion.get("signCount");
        if (signCountObj instanceof Number n) {
            signCount = n.longValue();
        }

        return responseMapper.toResponseAcceptedForStepUp(
                authenticationFacade.authenticate(new WebAuthnCredential(
                        credentialId, challenge, signCount,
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
