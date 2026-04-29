package com.dtached.payment.api.controller;

import com.dtached.payment.api.request.*;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.payment.application.checkout.CheckoutIntent;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.application.checkout.CheckoutSession;
import com.dtached.payment.application.service.PaymentFulfillmentService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.payment.application.service.PaymentService;
import com.dtached.payment.domain.entity.StripeWebhookEvent;
import com.dtached.payment.infrastructure.repository.StripeWebhookEventRepository;
import org.springframework.data.domain.PageRequest;
import com.stripe.exception.StripeException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * Stripe checkout endpoints — delegate to {@link CheckoutOrchestrator} for
 * all checkout flows (RFC C2 #331). The controller builds sealed
 * {@link CheckoutIntent} variants from validated request DTOs and returns the
 * wire-compatible {sessionId, url} map via {@link CheckoutSession#toClientMap}.
 *
 * <p>Lifecycle endpoints (history queries, revenue summary, refund) still
 * route through {@link PaymentService} / {@link PaymentQueryService}.</p>
 *
 * <p>Exception mapping is handled centrally by
 * {@link com.dtached.config.GlobalExceptionHandler}:
 * {@code StripeException} → 502, {@code IllegalArgumentException} → 400,
 * {@code IllegalStateException} → 409, {@code UserNotFoundException} → 404.</p>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/api/payments")
public class PaymentController {

    private final CheckoutOrchestrator orchestrator;
    private final PaymentService paymentService;
    private final PaymentFulfillmentService paymentFulfillmentService;
    private final PaymentQueryService paymentQueryService;
    private final StripeWebhookEventRepository stripeWebhookEventRepository;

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
    public ResponseEntity<Map<String, String>> checkoutPlayerCard(Authentication auth)
            throws StripeException {
        CheckoutSession session = orchestrator.start(
                new CheckoutIntent.PlayerCardSelf(auth.getName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(session.toClientMap());
    }

    /**
     * Create checkout session for Player Card — paid by coach/manager.
     */
    @PostMapping("/checkout/player-card-by-coach")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> checkoutPlayerCardByCoach(
            Authentication auth,
            @Valid @RequestBody PlayerCardCoachCheckoutRequest request
    ) throws StripeException {
        CheckoutSession session = orchestrator.start(
                new CheckoutIntent.PlayerCardByCoach(auth.getName(), request.getPlayerId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(session.toClientMap());
    }

    /**
     * Create checkout session for Team Tournament Entry.
     */
    @PostMapping("/checkout/team-entry")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> checkoutTeamEntry(
            Authentication auth,
            @Valid @RequestBody TeamEntryCheckoutRequest request
    ) throws StripeException {
        if (request.getEventRegistrationId() == null) {
            throw new IllegalArgumentException(
                    "eventRegistrationId is required for team entry checkout.");
        }
        CheckoutSession session = orchestrator.start(
                new CheckoutIntent.TeamEntry(
                        auth.getName(),
                        request.getTeamId(),
                        request.getEventRegistrationId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(session.toClientMap());
    }

    /**
     * Upgrade a registration to a higher-priced package (pay the difference).
     */
    @PostMapping("/checkout/upgrade-package")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> checkoutPackageUpgrade(
            Authentication auth,
            @Valid @RequestBody PackageUpgradeCheckoutRequest request
    ) throws StripeException {
        CheckoutSession session = orchestrator.start(
                new CheckoutIntent.PackageUpgrade(
                        auth.getName(),
                        request.getTeamId(),
                        request.getEventRegistrationId(),
                        request.getNewPackageId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(session.toClientMap());
    }

    /**
     * Coach paying an admin-quoted uniform request (issue #101, Plan 3).
     *
     * <p>Dynamic pricing: amount comes from
     * {@code UniformRequest.quoteAmountCents}, not a pricing tier. The request
     * must be in {@code QUOTED} status and owned by the calling coach; both
     * checks live in {@code UniformRequestCheckoutStrategy#resolve}.</p>
     */
    @PostMapping("/checkout/uniform-request/{id}")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> checkoutUniformRequest(
            @PathVariable Long id,
            Authentication auth
    ) throws StripeException {
        CheckoutSession session = orchestrator.start(
                new CheckoutIntent.UniformRequestPayment(auth.getName(), id));
        return ResponseEntity.status(HttpStatus.CREATED).body(session.toClientMap());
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
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> checkoutCoachBulk(
            Authentication auth,
            @Valid @RequestBody BulkCheckoutRequest request
    ) throws StripeException {
        List<Long> cardIds = request.getPlayerCardPlayerIds() != null
                ? request.getPlayerCardPlayerIds() : List.of();
        List<Long> regIds = request.getEventEntries() != null
                ? request.getEventEntries().stream()
                        .map(BulkCheckoutRequest.BulkCheckoutEventEntry::getEventRegistrationId)
                        .toList()
                : List.of();

        CheckoutSession session = orchestrator.start(
                new CheckoutIntent.BulkCoach(auth.getName(), cardIds, regIds));
        return ResponseEntity.status(HttpStatus.CREATED).body(session.toClientMap());
    }

    /**
     * Stripe webhook handler — no auth required.
     *
     * <p>Intentionally keeps its own try-catch: the webhook path has special
     * response-body semantics (plain String, not JSON ErrorResponse) and must
     * distinguish "Invalid webhook signature" → 403 from generic failures →
     * 400 without going through the JSON-body ControllerAdvice.</p>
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
                // Already logged in PaymentFulfillmentService at the source —
                // don't re-log a stack trace for the noisy "test endpoint" case.
                return ResponseEntity.status(403).body("Invalid signature");
            }
            // Log the full stack trace BEFORE returning so 4xx returns to Stripe
            // are forensically debuggable. The webhook handler is the only
            // money-handling code path that runs without an authenticated user
            // — silent 400s here directly cause stuck-PENDING payments.
            log.error("[STRIPE-WEBHOOK] handler failed; returning 400 to Stripe", e);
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
     * Admin: recent Stripe webhook deliveries (#943).
     *
     * <p>Returns the audit rows persisted by every POST to
     * {@code /api/payments/webhook}, regardless of success — including
     * signature failures that never reach the orchestrator. Filterable
     * to failures only via {@code ?failuresOnly=true}.
     */
    @GetMapping("/admin/webhook-events")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<StripeWebhookEvent>> getWebhookEvents(
            @RequestParam(value = "failuresOnly", defaultValue = "false") boolean failuresOnly,
            @RequestParam(value = "limit", defaultValue = "50") int limit
    ) {
        PageRequest page = PageRequest.of(0, Math.min(Math.max(limit, 1), 200));
        List<StripeWebhookEvent> rows = failuresOnly
                ? stripeWebhookEventRepository.findBySuccessFalseOrderByReceivedAtDesc(page)
                : stripeWebhookEventRepository.findAllByOrderByReceivedAtDesc(page).getContent();
        return ResponseEntity.ok(rows);
    }

    /**
     * Admin: replay {@code checkout.session.completed} events from the Stripe
     * API to recover from missed webhook deliveries (#943).
     *
     * <p>Idempotent — the orchestrator skips already-COMPLETED Payment rows.
     */
    @PostMapping("/admin/reconcile-stripe")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PaymentFulfillmentService.ReconcileResult> reconcileFromStripe(
            @RequestParam(value = "sinceEpochSeconds", required = false) Long sinceEpochSeconds
    ) throws StripeException {
        log.info("[ADMIN] Stripe reconcile requested since={}", sinceEpochSeconds);
        return ResponseEntity.ok(paymentFulfillmentService.reconcileFromStripe(sinceEpochSeconds));
    }

    /**
     * Admin: refund a completed payment via Stripe.
     */
    @PostMapping("/admin/{paymentId}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> refundPayment(
            @PathVariable Long paymentId,
            @RequestBody(required = false) RefundRequest request,
            Authentication auth) throws StripeException {
        Long amountCents = request != null ? request.getAmountCents() : null;
        return ResponseEntity.ok(
                paymentService.refundPayment(paymentId, auth.getName(), amountCents));
    }
}
