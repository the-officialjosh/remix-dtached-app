package com.dtached.dtached.controller;

import com.dtached.dtached.model.Payment;
import com.dtached.dtached.model.PricingTier;
import com.dtached.dtached.service.PaymentFulfillmentService;
import com.dtached.dtached.service.PaymentQueryService;
import com.dtached.dtached.service.PaymentService;
import com.stripe.exception.StripeException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentFulfillmentService paymentFulfillmentService;
    private final PaymentQueryService paymentQueryService;

    /**
     * Get available pricing tiers.
     */
    @GetMapping("/tiers")
    public ResponseEntity<List<PricingTier>> getPricingTiers() {
        return ResponseEntity.ok(paymentQueryService.getPricingTiers());
    }

    /**
     * Create checkout session for Player Card purchase.
     */
    @PostMapping("/checkout/player-card")
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<Map<String, String>> checkoutPlayerCard(Authentication auth) {
        try {
            Map<String, String> result = paymentService.createPlayerCardCheckout(auth.getName());
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Create checkout session for Player Card — paid by coach/manager on behalf of player.
     */
    @PostMapping("/checkout/player-card-by-coach")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutPlayerCardByCoach(
            Authentication auth,
            @RequestBody Map<String, Long> body
    ) {
        Long playerId = body.get("playerId");
        if (playerId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "playerId is required"));
        }
        try {
            Map<String, String> result = paymentService.createPlayerCardCheckoutByCoach(auth.getName(), playerId);
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Create checkout session for Team Tournament Entry.
     * Uses flat package pricing — no more per-slot math.
     */
    @PostMapping("/checkout/team-entry")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutTeamEntry(
            Authentication auth,
            @RequestBody Map<String, Object> body
    ) {
        Long teamId = body.get("teamId") != null ? ((Number) body.get("teamId")).longValue() : null;
        if (teamId == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "teamId is required"));
        }
        Long eventRegistrationId = body.get("eventRegistrationId") != null
                ? ((Number) body.get("eventRegistrationId")).longValue() : null;
        try {
            Map<String, String> result = paymentService.createTeamEntryCheckout(
                    auth.getName(), teamId, eventRegistrationId);
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Upgrade a registration to a higher-priced package (pay the difference).
     */
    @PostMapping("/checkout/upgrade-package")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutPackageUpgrade(
            Authentication auth,
            @RequestBody Map<String, Object> body
    ) {
        Long teamId = body.get("teamId") != null ? ((Number) body.get("teamId")).longValue() : null;
        Long eventRegistrationId = body.get("eventRegistrationId") != null ? ((Number) body.get("eventRegistrationId")).longValue() : null;
        Long newPackageId = body.get("newPackageId") != null ? ((Number) body.get("newPackageId")).longValue() : null;
        if (teamId == null || eventRegistrationId == null || newPackageId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "teamId, eventRegistrationId, and newPackageId are required"));
        }
        try {
            Map<String, String> result = paymentService.createPackageUpgradeCheckout(
                    auth.getName(), teamId, eventRegistrationId, newPackageId);
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Create checkout session for Player paying own event entry.
     */
    @PostMapping("/checkout/player-event")
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<Map<String, String>> checkoutPlayerEvent(
            Authentication auth,
            @RequestBody Map<String, Long> body
    ) {
        Long eventRegistrationId = body.get("eventRegistrationId");
        if (eventRegistrationId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "eventRegistrationId is required"));
        }
        try {
            Map<String, String> result = paymentService.createPlayerEventCheckout(auth.getName(), eventRegistrationId);
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Create checkout session for Coach paying for multiple items at once.
     */
    @PostMapping("/checkout/coach-bulk")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutCoachBulk(
            Authentication auth,
            @RequestBody Map<String, Object> body
    ) {
        try {
            @SuppressWarnings("unchecked")
            List<Number> rawPlayerIds = (List<Number>) body.get("playerCardPlayerIds");
            List<Long> playerCardPlayerIds = rawPlayerIds != null
                    ? rawPlayerIds.stream().map(Number::longValue).toList()
                    : List.of();

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> eventEntries = (List<Map<String, Object>>) body.get("eventEntries");

            Map<String, String> result = paymentService.createBulkCoachCheckout(
                    auth.getName(), playerCardPlayerIds, eventEntries);
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Stripe webhook handler — no auth required.
     */
    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String sigHeader
    ) {
        if (sigHeader == null || sigHeader.isBlank()) {
            return ResponseEntity.status(403).body("Missing Stripe-Signature header");
        }
        try {
            paymentFulfillmentService.handleWebhook(payload, sigHeader);
            return ResponseEntity.ok("OK");
        } catch (RuntimeException e) {
            if (e.getMessage() != null && e.getMessage().contains("Invalid webhook signature")) {
                return ResponseEntity.status(403).body("Invalid signature");
            }
            return ResponseEntity.badRequest().body("Webhook error: " + e.getMessage());
        }
    }

    /**
     * Get current user's payment history.
     */
    @GetMapping("/my")
    public ResponseEntity<List<Payment>> getMyPayments(Authentication auth) {
        return ResponseEntity.ok(paymentQueryService.getUserPayments(auth.getName()));
    }

    /**
     * Admin: get all payments.
     */
    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Payment>> getAllPayments() {
        return ResponseEntity.ok(paymentQueryService.getAllPayments());
    }

    /**
     * Admin: revenue summary.
     */
    @GetMapping("/admin/revenue")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getRevenueSummary() {
        return ResponseEntity.ok(paymentQueryService.getRevenueSummary());
    }

    /**
     * Admin: refund a completed payment via Stripe.
     */
    @PostMapping("/admin/{paymentId}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> refundPayment(
            @PathVariable Long paymentId,
            @RequestBody(required = false) Map<String, Object> body,
            Authentication auth) {
        try {
            Long amountCents = null;
            if (body != null && body.get("amountCents") != null) {
                amountCents = ((Number) body.get("amountCents")).longValue();
            }
            Map<String, String> result = paymentService.refundPayment(paymentId, auth.getName(), amountCents);
            return ResponseEntity.ok(result);
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Stripe refund failed: " + e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
