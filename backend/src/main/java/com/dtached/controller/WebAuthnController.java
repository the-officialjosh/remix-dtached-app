package com.dtached.controller;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthResultHttpMapper;
import com.dtached.auth.facade.AuthenticationFacade;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.dto.AuthResponse;
import com.dtached.service.WebAuthnService;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final ObjectMapper objectMapper;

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
            @RequestBody Map<String, Object> body,
            jakarta.servlet.http.HttpServletRequest httpRequest
    ) {
        String challengeId = (String) body.get("challengeId");
        // responseJson may arrive either as a raw string or (for backwards
        // compatibility with hand-rolled clients) as a nested JSON object —
        // normalize to a string before handing to the validator.
        Object response = body.get("responseJson");
        String responseJson = switch (response) {
            case String s -> s;
            case Map<?, ?> m -> writeJsonSafe(m);
            case null -> null;
            default -> response.toString();
        };

        return responseMapper.toResponseAcceptedForStepUp(
                authenticationFacade.authenticate(new WebAuthnCredential(
                        challengeId, responseJson,
                        AuthContext.fromHttp(httpRequest))));
    }

    private String writeJsonSafe(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            log.warn("Failed to serialize nested assertion payload", e);
            return null;
        }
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
