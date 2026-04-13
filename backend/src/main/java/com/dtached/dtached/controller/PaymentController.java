package com.dtached.dtached.controller;

import com.dtached.dtached.dto.request.*;
import com.dtached.dtached.model.Payment;
import com.dtached.dtached.model.PricingTier;
import com.dtached.dtached.service.PaymentFulfillmentService;
import com.dtached.dtached.service.PaymentQueryService;
import com.dtached.dtached.service.PaymentService;
import com.stripe.exception.StripeException;
import jakarta.validation.Valid;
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
            @Valid @RequestBody PlayerCardCoachCheckoutRequest request
    ) {
        try {
            Map<String, String> result = paymentService.createPlayerCardCheckoutByCoach(
                    auth.getName(), request.getPlayerId());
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
            @Valid @RequestBody TeamEntryCheckoutRequest request
    ) {
        try {
            Map<String, String> result = paymentService.createTeamEntryCheckout(
                    auth.getName(), request.getTeamId(), request.getEventRegistrationId());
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
            @Valid @RequestBody PackageUpgradeCheckoutRequest request
    ) {
        try {
            Map<String, String> result = paymentService.createPackageUpgradeCheckout(
                    auth.getName(), request.getTeamId(), request.getEventRegistrationId(), request.getNewPackageId());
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
            @Valid @RequestBody PlayerEventCheckoutRequest request
    ) {
        try {
            Map<String, String> result = paymentService.createPlayerEventCheckout(
                    auth.getName(), request.getEventRegistrationId());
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
            @Valid @RequestBody BulkCheckoutRequest request
    ) {
        try {
            List<Long> playerCardPlayerIds = request.getPlayerCardPlayerIds() != null
                    ? request.getPlayerCardPlayerIds() : List.of();

            // Convert DTO event entries to the Map format the service expects
            List<Map<String, Object>> eventEntries = null;
            if (request.getEventEntries() != null) {
                eventEntries = request.getEventEntries().stream()
                        .map(e -> Map.<String, Object>of("eventRegistrationId", e.getEventRegistrationId()))
                        .toList();
            }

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
            @RequestBody(required = false) RefundRequest request,
            Authentication auth) {
        try {
            Long amountCents = request != null ? request.getAmountCents() : null;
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
