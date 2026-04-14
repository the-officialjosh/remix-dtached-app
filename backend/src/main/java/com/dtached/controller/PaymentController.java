package com.dtached.controller;

import com.dtached.dto.request.*;
import com.dtached.model.Payment;
import com.dtached.model.PricingTier;
import com.dtached.payment.checkout.CheckoutIntent;
import com.dtached.payment.checkout.CheckoutOrchestrator;
import com.dtached.payment.checkout.CheckoutSession;
import com.dtached.service.PaymentFulfillmentService;
import com.dtached.service.PaymentQueryService;
import com.dtached.service.PaymentService;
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

/**
 * Stripe checkout endpoints — delegate to {@link CheckoutOrchestrator} for
 * all checkout flows (RFC C2 #331). The controller builds sealed
 * {@link CheckoutIntent} variants from validated request DTOs and returns the
 * wire-compatible {sessionId, url} map via {@link CheckoutSession#toClientMap}.
 *
 * <p>Lifecycle endpoints (history queries, revenue summary, refund) still
 * route through {@link PaymentService} / {@link PaymentQueryService}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payments")
public class PaymentController {

    private final CheckoutOrchestrator orchestrator;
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
     * Create checkout session for Player Card purchase (self-paid).
     */
    @PostMapping("/checkout/player-card")
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<Map<String, String>> checkoutPlayerCard(Authentication auth) {
        try {
            CheckoutSession session = orchestrator.start(
                    new CheckoutIntent.PlayerCardSelf(auth.getName()));
            return ResponseEntity.ok(session.toClientMap());
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Create checkout session for Player Card — paid by coach/manager.
     */
    @PostMapping("/checkout/player-card-by-coach")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutPlayerCardByCoach(
            Authentication auth,
            @Valid @RequestBody PlayerCardCoachCheckoutRequest request
    ) {
        try {
            CheckoutSession session = orchestrator.start(
                    new CheckoutIntent.PlayerCardByCoach(auth.getName(), request.getPlayerId()));
            return ResponseEntity.ok(session.toClientMap());
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Create checkout session for Team Tournament Entry.
     */
    @PostMapping("/checkout/team-entry")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutTeamEntry(
            Authentication auth,
            @Valid @RequestBody TeamEntryCheckoutRequest request
    ) {
        try {
            if (request.getEventRegistrationId() == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "eventRegistrationId is required for team entry checkout."));
            }
            CheckoutSession session = orchestrator.start(
                    new CheckoutIntent.TeamEntry(
                            auth.getName(),
                            request.getTeamId(),
                            request.getEventRegistrationId()));
            return ResponseEntity.ok(session.toClientMap());
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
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
            CheckoutSession session = orchestrator.start(
                    new CheckoutIntent.PackageUpgrade(
                            auth.getName(),
                            request.getTeamId(),
                            request.getEventRegistrationId(),
                            request.getNewPackageId()));
            return ResponseEntity.ok(session.toClientMap());
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Player paying own event entry — deprecated; event fees are team-level.
     */
    @PostMapping("/checkout/player-event")
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<Map<String, String>> checkoutPlayerEvent(
            @Valid @RequestBody PlayerEventCheckoutRequest ignoredRequest
    ) {
        return ResponseEntity.badRequest()
                .body(Map.of("error",
                        "Individual player event payments are no longer supported. "
                                + "Event fees are managed at the team level."));
    }

    /**
     * Coach paying multiple items at once.
     */
    @PostMapping("/checkout/coach-bulk")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> checkoutCoachBulk(
            Authentication auth,
            @Valid @RequestBody BulkCheckoutRequest request
    ) {
        try {
            List<Long> cardIds = request.getPlayerCardPlayerIds() != null
                    ? request.getPlayerCardPlayerIds() : List.of();
            List<Long> regIds = request.getEventEntries() != null
                    ? request.getEventEntries().stream()
                            .map(BulkCheckoutRequest.BulkCheckoutEventEntry::getEventRegistrationId)
                            .toList()
                    : List.of();

            CheckoutSession session = orchestrator.start(
                    new CheckoutIntent.BulkCoach(auth.getName(), cardIds, regIds));
            return ResponseEntity.ok(session.toClientMap());
        } catch (StripeException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "Payment service error: " + e.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException e) {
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
