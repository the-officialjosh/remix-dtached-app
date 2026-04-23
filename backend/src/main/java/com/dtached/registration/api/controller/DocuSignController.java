package com.dtached.registration.api.controller;

import com.dtached.player.domain.entity.Player;
import com.dtached.registration.application.service.DocuSignService;
import com.dtached.shared.security.PublicEndpoint;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
    @PreAuthorize("isAuthenticated()")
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
    @PublicEndpoint(reason = "DocuSign Connect callback — verified via HMAC header, no JWT")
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
    @PreAuthorize("isAuthenticated()")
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
     * Trusts the DocuSign embedded-signing return event: marks the
     * authenticated player's waiver SIGNED unconditionally. Called by the
     * frontend the moment the browser returns from DocuSign with
     * {@code ?event=signing_complete}. Idempotent.
     */
    @PostMapping("/confirm-signed")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> confirmSigned(Authentication auth) {
        try {
            Player player = docuSignService.getPlayerByEmail(auth.getName());
            docuSignService.markWaiverSigned(player);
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

    /**
     * Actively pulls envelope status from DocuSign for the authenticated player
     * and updates the player's waiver record if their own recipient has completed.
     * Kept as a secondary safety net alongside {@code /confirm-signed}.
     */
    @PostMapping("/sync")
    @PreAuthorize("isAuthenticated()")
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
