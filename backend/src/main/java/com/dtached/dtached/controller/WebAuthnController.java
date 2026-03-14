package com.dtached.dtached.controller;

import com.dtached.dtached.service.WebAuthnService;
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

    @PostMapping("/login/finish")
    public ResponseEntity<Map<String, Object>> finishAuthentication(
            @RequestBody Map<String, Object> assertion
    ) {
        return ResponseEntity.ok(webAuthnService.finishAuthentication(assertion));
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
