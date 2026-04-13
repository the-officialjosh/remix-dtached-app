package com.dtached.dtached.controller;

import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.User;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.DocuSignService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/docusign")
@RequiredArgsConstructor
public class DocuSignController {

    private final DocuSignService docuSignService;
    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @PostMapping("/sign")
    public ResponseEntity<?> initiateWaiverSigning(
            Authentication auth,
            @RequestParam(value = "returnPath", defaultValue = "/registration") String returnPath) {
        try {
            String email = auth.getName();
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            Player player = playerRepository.findFirstByUserId(user.getId())
                    .orElseThrow(() -> new RuntimeException("No player profile found"));

            String returnUrl = frontendUrl + returnPath + "?event=signing_complete";
            String signingUrl = docuSignService.createEnvelopeAndGetSigningUrl(player, returnUrl);

            return ResponseEntity.ok(Map.of("signingUrl", signingUrl));
        } catch (IllegalStateException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "DocuSign is not configured"));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to initiate signing: " + e.getMessage()));
        }
    }

    @PostMapping("/webhook")
    public ResponseEntity<?> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "X-DocuSign-Signature-1", required = false) String hmacHeader) {
        if (hmacHeader == null || hmacHeader.isBlank()) {
            return ResponseEntity.status(403).body(Map.of("error", "Missing signature header"));
        }
        try {
            docuSignService.handleWebhook(payload, hmacHeader);
            return ResponseEntity.ok("OK");
        } catch (IllegalStateException e) {
            // Webhook secret not configured — tell provider to retry later
            return ResponseEntity.status(503).body(Map.of("error", "Webhook not configured"));
        } catch (RuntimeException e) {
            // Invalid signature
            return ResponseEntity.status(403).body(Map.of("error", "Invalid signature"));
        }
    }

    @GetMapping("/status")
    public ResponseEntity<?> getWaiverStatus(Authentication auth) {
        try {
            String email = auth.getName();
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            Player player = playerRepository.findFirstByUserId(user.getId())
                    .orElseThrow(() -> new RuntimeException("No player profile found"));

            return ResponseEntity.ok(Map.of("waiverStatus", player.getWaiverStatus()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }
}
