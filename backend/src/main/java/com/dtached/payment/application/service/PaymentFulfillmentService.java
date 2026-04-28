package com.dtached.payment.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.Dispute;
import com.stripe.model.Event;
import com.stripe.model.EventCollection;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.EventListParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Consumes Stripe webhook events, routes checkout completions through the
 * {@link CheckoutOrchestrator} (RFC C2 #331), and handles the remaining
 * webhook types (refunds, disputes) that aren't part of the checkout
 * orchestration.
 *
 * <p>Per RFC C1 (#330), registration mutations travel exclusively as sealed
 * {@link RegistrationFulfillment} intents through the
 * {@link RegistrationFulfillmentGateway} port — no direct writes.</p>
 *
 * <p>Per RFC B1 (#328), downstream fanout (receipt emails, in-app
 * notifications, audit trail for non-disputed flows) rides on AFTER_COMMIT
 * listeners against {@link PaymentFulfilled} / {@link CheckoutCompleted}.</p>
 *
 * <p>Per issue #343: registration mutations on checkout completion flow
 * through {@code CheckoutOrchestrator.settle()}, which dispatches to the
 * per-payment-type strategy's {@code settle()} — which in turn uses
 * {@link RegistrationFulfillmentGateway#apply}. No direct
 * {@code registrationRepository.save} ever runs from this service.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentFulfillmentService {

    private final PaymentRepository paymentRepository;
    private final CheckoutOrchestrator orchestrator;
    private final RegistrationFulfillmentGateway fulfillmentGateway;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final UniformRequestRepository uniformRequestRepository;
    private final StripeWebhookEventAuditWriter webhookAudit;

    @Value("${stripe.webhook-secret:whsec_placeholder}")
    private String webhookSecret;

    /** Handle Stripe webhook events. */
    @Transactional
    public void handleWebhook(String payload, String sigHeader) {
        boolean signaturePresent = sigHeader != null && !sigHeader.isBlank();
        log.info("[STRIPE-WEBHOOK] received payload (length={}, signature={})",
                payload != null ? payload.length() : 0,
                signaturePresent ? "present" : "missing");

        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.error("[STRIPE-WEBHOOK] signature verification failed: {}", e.getMessage());
            webhookAudit.record(null, null, signaturePresent, payload, false,
                    "Invalid signature: " + e.getMessage(), 403);
            throw new RuntimeException("Invalid webhook signature");
        } catch (Exception e) {
            log.error("[STRIPE-WEBHOOK] payload parsing failed", e);
            webhookAudit.record(null, null, signaturePresent, payload, false,
                    "Parse failure: " + e.getMessage(), 400);
            throw new RuntimeException("Invalid webhook payload");
        }

        log.info("[STRIPE-WEBHOOK] dispatching event id={} type={}", event.getId(), event.getType());

        try {
            dispatchEvent(event);
            webhookAudit.record(event.getId(), event.getType(), signaturePresent, payload, true, null, 200);
        } catch (RuntimeException e) {
            log.error("[STRIPE-WEBHOOK] dispatch failed for event {}: {}", event.getId(), e.getMessage(), e);
            webhookAudit.record(event.getId(), event.getType(), signaturePresent, payload, false,
                    e.getClass().getSimpleName() + ": " + e.getMessage(), 400);
            throw e;
        }
    }

    private void dispatchEvent(Event event) {
        switch (event.getType()) {
            case "checkout.session.completed" -> {
                Session session = (Session) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (session == null) {
                    log.warn("[STRIPE-WEBHOOK] checkout.session.completed payload deserialized to null (event {})",
                            event.getId());
                    return;
                }
                log.info("[STRIPE-WEBHOOK] settling checkout session {}", session.getId());
                handleCheckoutComplete(session);
            }
            case "charge.refunded" -> {
                Charge charge = (Charge) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (charge != null) {
                    handleChargeRefunded(charge);
                }
            }
            case "charge.dispute.created" -> {
                Dispute dispute = (Dispute) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (dispute != null) {
                    handleDisputeCreated(dispute);
                }
            }
            default -> log.info("[STRIPE-WEBHOOK] unhandled event type: {}", event.getType());
        }
    }

    /**
     * Delegates the per-payment flip + per-row strategy dispatch to
     * {@link CheckoutOrchestrator#settle}, then publishes the RFC B1 events
     * for receipt emails / audit / notifications.
     */
    private void handleCheckoutComplete(Session session) {
        List<Payment> settled = orchestrator.settle(session);
        if (settled.isEmpty()) {
            // Either nothing to do (missing session) or all already COMPLETED —
            // orchestrator already logged the reason.
            return;
        }

        for (Payment payment : settled) {
            events.publishEvent(PaymentFulfilled.of(
                    payment.getId(),
                    payment.getUser() != null ? payment.getUser().getId() : null,
                    payment.getPaymentType(),
                    payment.getAmountCents(),
                    payment.getCurrency(),
                    targetIdFor(payment)));
        }

        // One CheckoutCompleted per session (distinct from per-payment fanout)
        // — lets a listener tie together bulk-payment UX like "3 registrations
        // confirmed in one receipt".
        //
        // Aggregate totalAmountCents across every settled row so the receipt
        // email and in-app notification render the full session total, not
        // just the first line item's amount (issue #350).
        Payment primary = settled.get(0);
        int totalCents = settled.stream()
                .mapToInt(Payment::getAmountCents)
                .sum();
        events.publishEvent(CheckoutCompleted.of(
                primary.getId(),
                primary.getUser() != null ? primary.getUser().getId() : null,
                session.getId(),
                BigDecimal.valueOf(primary.getAmountCents()).movePointLeft(2),
                totalCents,
                primary.getCurrency(),
                primary.getPaymentType(),
                targetIdFor(primary)));

        log.info("Fulfilled {} payment(s) for session {}", settled.size(), session.getId());
    }

    /**
     * Recovery path for #943: re-fetch recent {@code checkout.session.completed}
     * events from the Stripe API and run each one through the same settle()
     * pipeline the live webhook would have, bypassing signature verification
     * (the events are pulled from Stripe directly, not received over HTTP).
     *
     * <p>The orchestrator's per-row idempotency guard (see
     * {@link com.dtached.payment.application.checkout.CheckoutOrchestrator#settle})
     * makes re-runs safe — already-COMPLETED Payment rows are skipped.
     *
     * @param sinceEpochSeconds lower bound for {@code created} on the Stripe
     *                          event listing. Pass {@code null} to default to
     *                          30 days ago.
     */
    @Transactional
    public ReconcileResult reconcileFromStripe(Long sinceEpochSeconds) throws StripeException {
        long cutoff = sinceEpochSeconds != null
                ? sinceEpochSeconds
                : Instant.now().minusSeconds(30L * 24 * 60 * 60).getEpochSecond();

        log.info("[STRIPE-RECONCILE] fetching checkout.session.completed events since={}", cutoff);

        EventListParams params = EventListParams.builder()
                .setType("checkout.session.completed")
                .setCreated(EventListParams.Created.builder().setGte(cutoff).build())
                .setLimit(100L)
                .build();

        int scanned = 0, settled = 0, alreadyCompleted = 0, notFound = 0, failed = 0;
        EventCollection firstPage = Event.list(params);
        for (Event event : firstPage.autoPagingIterable()) {
            scanned++;
            Session session = (Session) event.getDataObjectDeserializer()
                    .getObject().orElse(null);
            if (session == null) {
                failed++;
                log.warn("[STRIPE-RECONCILE] event {} payload deserialized to null", event.getId());
                continue;
            }
            try {
                var outcome = orchestrator.settleWithOutcome(session);
                settled += outcome.settled();
                alreadyCompleted += outcome.alreadyCompleted();
                notFound += outcome.notFound();
            } catch (RuntimeException e) {
                failed++;
                log.error("[STRIPE-RECONCILE] failed to replay event {}: {}",
                        event.getId(), e.getMessage(), e);
            }
        }

        log.info("[STRIPE-RECONCILE] done — scanned={} settled={} alreadyCompleted={} notFound={} failed={}",
                scanned, settled, alreadyCompleted, notFound, failed);

        return new ReconcileResult(scanned, settled, alreadyCompleted, notFound, failed);
    }

    /**
     * Replay a single Stripe checkout session through the settle pipeline.
     * Exposed for the admin UI per-row "replay" action and for tests.
     */
    @Transactional
    public void replayCheckoutComplete(Session session) {
        handleCheckoutComplete(session);
    }

    /** Result of a {@link #reconcileFromStripe} run, returned to the admin UI. */
    public record ReconcileResult(
            int eventsScanned,
            int paymentsSettled,
            int paymentsAlreadyCompleted,
            int paymentsNotFound,
            int eventsFailed
    ) {}

    /** Map a payment to the id of its downstream target (player, registration, …). */
    private Long targetIdFor(Payment payment) {
        return switch (payment.getPaymentType()) {
            case "PLAYER_CARD_SELF", "PLAYER_CARD_BY_COACH" ->
                    payment.getPlayer() != null ? payment.getPlayer().getId() : null;
            case "TEAM_ENTRY", "PLAYER_EVENT_ENTRY", "PACKAGE_UPGRADE" -> payment.getEventRegistrationId();
            case "UNIFORM_REQUEST" -> uniformRequestRepository.findByPayment_Id(payment.getId())
                    .map(UniformRequest::getId)
                    .orElse(null);
            default -> null;
        };
    }

    private void handleChargeRefunded(Charge charge) {
        String paymentIntentId = charge.getPaymentIntent();
        if (paymentIntentId == null) {
            log.warn("charge.refunded event has no payment intent ID");
            return;
        }
        paymentRepository.findByStripePaymentIntentId(paymentIntentId).ifPresentOrElse(payment -> {
            boolean fullyRefunded = Boolean.TRUE.equals(charge.getRefunded());
            if (fullyRefunded) {
                // Idempotent: ignore webhook retries on already-refunded rows.
                if (!"REFUNDED".equals(payment.getStatus())) {
                    payment.refund("Stripe charge.refunded webhook");
                }
                // Propagate to the registration if this payment backed one.
                // All registration writes travel as sealed fulfillment intents
                // (RFC C1).
                if (payment.getEventRegistrationId() != null
                        && isRegistrationPayment(payment)) {
                    fulfillmentGateway.apply(
                            new RegistrationFulfillment.Refunded(payment.getEventRegistrationId()));
                }
            } else if (!"REFUNDED".equals(payment.getStatus())) {
                payment.setStatus("PARTIALLY_REFUNDED");
            }
            paymentRepository.save(payment);
            log.info("Payment {} status updated to {} via charge.refunded webhook",
                    payment.getId(), payment.getStatus());
        }, () -> log.warn("No payment found for payment intent: {} (charge.refunded)", paymentIntentId));
    }

    private void handleDisputeCreated(Dispute dispute) {
        String paymentIntentId = dispute.getPaymentIntent();
        if (paymentIntentId == null) {
            log.warn("charge.dispute.created event has no payment intent ID");
            return;
        }
        paymentRepository.findByStripePaymentIntentId(paymentIntentId).ifPresentOrElse(payment -> {
            String previousStatus = payment.getStatus();
            payment.setStatus("DISPUTED");
            paymentRepository.save(payment);
            auditService.logAction("PAYMENT", payment.getId(), "DISPUTE_CREATED", null,
                    Map.of("previousStatus", previousStatus, "disputeId", dispute.getId(),
                            "reason", dispute.getReason() != null ? dispute.getReason() : "unknown"),
                    "Stripe dispute opened for payment #" + payment.getId() + " (PI: " + paymentIntentId + ")");
            log.warn("Payment {} marked DISPUTED — dispute: {}, reason: {}",
                    payment.getId(), dispute.getId(), dispute.getReason());
        }, () -> log.warn("No payment found for payment intent: {} (charge.dispute.created)", paymentIntentId));
    }

    /**
     * Does this payment back an event registration (team entry or upgrade)?
     * Used to decide whether a refund should propagate to the registration.
     */
    private boolean isRegistrationPayment(Payment payment) {
        String type = payment.getPaymentType();
        return "TEAM_ENTRY".equals(type)
                || "PLAYER_EVENT_ENTRY".equals(type)
                || "PACKAGE_UPGRADE".equals(type);
    }
}
