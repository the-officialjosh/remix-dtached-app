package com.dtached.registration.api.controller;

import com.dtached.player.domain.entity.Player;
import com.dtached.registration.application.service.DocuSignService;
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

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @PostMapping("/sign")
    public ResponseEntity<?> initiateWaiverSigning(
            Authentication auth,
            @RequestParam(value = "returnPath", defaultValue = "/registration") String returnPath) {
        try {
            Player player = docuSignService.getPlayerByEmail(auth.getName());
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
            Player player = docuSignService.getPlayerByEmail(auth.getName());
            return ResponseEntity.ok(Map.of("waiverStatus", player.getWaiverStatus()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Actively pulls envelope status from DocuSign for the authenticated player
     * and updates the player's waiver record if their own recipient has completed.
     * Called by the frontend right after DocuSign redirects back, so the UI
     * doesn't have to wait for Connect webhook delivery.
     */
    @PostMapping("/sync")
    public ResponseEntity<?> syncWaiverStatus(Authentication auth) {
        try {
            Player player = docuSignService.getPlayerByEmail(auth.getName());
            docuSignService.syncWaiverStatus(player);
            Map<String, Object> body = new java.util.HashMap<>();
            body.put("waiverStatus", player.getWaiverStatus());
            if (player.getWaiverSignedAt() != null) {
                body.put("waiverSignedAt", player.getWaiverSignedAt().toString());
            }
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", e.getMessage()));
        }
    }
}
