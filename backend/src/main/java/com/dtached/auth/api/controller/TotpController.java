package com.dtached.auth.api.controller;

import com.dtached.auth.application.service.TotpService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth/2fa")
@RequiredArgsConstructor
public class TotpController {

    private final TotpService totpService;

    @PostMapping("/setup")
    public ResponseEntity<Map<String, String>> setup(Authentication authentication) {
        TotpService.TotpSetupResponse response = totpService.generateSecret(authentication.getName());
        return ResponseEntity.ok(Map.of(
                "secret", response.secret(),
                "qrCode", response.qrCodeDataUri() != null ? response.qrCodeDataUri() : ""
        ));
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verify(
            Authentication authentication,
            @RequestBody Map<String, String> body
    ) {
        String code = body.get("code");
        if (code == null || code.length() != 6) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid code format"));
        }
        boolean valid = totpService.verifyAndEnable(authentication.getName(), code);
        if (valid) {
            return ResponseEntity.ok(Map.of("success", true, "message", "2FA enabled successfully"));
        }
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid code. Try again."));
    }

    @DeleteMapping
    public ResponseEntity<Map<String, Object>> disable(Authentication authentication) {
        totpService.disable(authentication.getName());
        return ResponseEntity.ok(Map.of("success", true, "message", "2FA disabled"));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Boolean>> status(Authentication authentication) {
        boolean enabled = totpService.is2faEnabled(authentication.getName());
        return ResponseEntity.ok(Map.of("enabled", enabled));
    }
}
