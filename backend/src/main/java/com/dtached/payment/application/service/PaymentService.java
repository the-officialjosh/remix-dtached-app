package com.dtached.payment.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Payment lifecycle — refund issuance and Stripe-configured checks.
 *
 * <p>Checkout creation moved to {@link CheckoutOrchestrator} in RFC C2
 * (#331). What remains here are the lifecycle concerns that don't fit the
 * intent-strategy pattern: issuing refunds (admin action), plus the
 * {@link #isStripeConfigured} proxy used by legacy callers.</p>
 *
 * <p>Per RFC C1, this service imports ZERO Event models — any registration
 * write (e.g. marking a refunded registration) travels as a sealed
 * {@link com.dtached.payment.port.RegistrationFulfillment} intent through
 * the {@link com.dtached.payment.port.RegistrationFulfillmentGateway}.</p>
 *
 * <p>Dependencies shrank from 9 to 4 (PaymentRepository,
 * CheckoutOrchestrator, AuditService, RegistrationFulfillmentGateway).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final CheckoutOrchestrator orchestrator;
    private final AuditService auditService;
    private final RegistrationFulfillmentGateway fulfillmentGateway;

    /** Delegates to the Stripe gateway configuration check. */
    public boolean isStripeConfigured() {
        return orchestrator.isStripeConfigured();
    }

    /**
     * Refund a completed payment via Stripe (admin only).
     *
     * @param amountCents if provided, issues a partial refund for that amount;
     *                    otherwise a full refund.
     */
    @Transactional
    public Map<String, String> refundPayment(Long paymentId, String adminEmail, Long amountCents)
            throws com.stripe.exception.StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments not configured");
        }
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new RuntimeException("Payment not found"));
        // Idempotency: if already fully refunded, return the existing state without
        // issuing a duplicate Stripe call. Partial-refund re-calls are not idempotent
        // because the amount to refund may differ.
        if ("REFUNDED".equals(payment.getStatus())) {
            log.info("Payment {} is already REFUNDED — skipping duplicate refund call by {}", paymentId, adminEmail);
            return Map.of(
                    "message", "Payment already refunded",
                    "refundId", "",
                    "amount", String.valueOf(payment.getAmountCents())
            );
        }
        if (!"COMPLETED".equals(payment.getStatus())) {
            throw new IllegalStateException("Only completed payments can be refunded");
        }
        if (payment.getStripePaymentIntentId() == null || payment.getStripePaymentIntentId().isBlank()) {
            throw new IllegalStateException("No Stripe payment intent found for this payment");
        }
        if (amountCents != null && amountCents > payment.getAmountCents()) {
            throw new IllegalStateException("Refund amount exceeds payment amount");
        }

        var paramsBuilder = com.stripe.param.RefundCreateParams.builder()
                .setPaymentIntent(payment.getStripePaymentIntentId());
        if (amountCents != null) {
            paramsBuilder.setAmount(amountCents);
        }
        com.stripe.model.Refund refund = com.stripe.model.Refund.create(paramsBuilder.build());

        boolean isPartial = amountCents != null && amountCents < payment.getAmountCents();
        if (isPartial) {
            // Partial refund keeps a residual balance claimable; not a full
            // state-machine transition, so the setter stays.
            payment.setStatus("PARTIALLY_REFUNDED");
        } else {
            payment.refund("Admin refund by " + adminEmail);
        }
        paymentRepository.save(payment);

        // Propagate Refunded intent directly so EventRegistration is updated
        // immediately, without relying solely on the Stripe webhook. Applying
        // Refunded twice (webhook follow-up) is idempotent — the adapter just
        // sets paymentStatus=REFUNDED again.
        if (!isPartial && payment.getEventRegistrationId() != null) {
            fulfillmentGateway.apply(new RegistrationFulfillment.Refunded(payment.getEventRegistrationId()));
            log.info("Payment {} — Refunded intent dispatched for registration {}",
                    paymentId, payment.getEventRegistrationId());
        }

        long refundedAmount = amountCents != null ? amountCents : payment.getAmountCents();
        log.info("Payment {} {}refunded ({}c) by admin {} — Stripe refund: {}",
                paymentId, isPartial ? "partially " : "", refundedAmount, adminEmail, refund.getId());

        auditService.logAction("PAYMENTS", paymentId, isPartial ? "PARTIAL_REFUND" : "REFUND", null, null,
                "Admin " + adminEmail + " refunded " + refundedAmount + "c — Stripe ID: " + refund.getId());

        return Map.of(
                "message", isPartial ? "Partial refund issued" : "Payment refunded successfully",
                "refundId", refund.getId(),
                "amount", String.valueOf(refundedAmount)
        );
    }
}
