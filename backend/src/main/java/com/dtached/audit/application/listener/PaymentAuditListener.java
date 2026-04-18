package com.dtached.audit.application.listener;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.audit.application.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * In-transaction audit rows for payment events:
 * {@link CheckoutCompleted} and {@link PaymentFulfilled}.
 *
 * <p>Because these listeners run under {@link EventListener} (synchronous,
 * same transaction) the audit row is tied to the fulfilment write — a failed
 * audit rolls the payment flip back. That is deliberate: a fulfilled payment
 * without its audit trail would break traceability of refunds and disputes.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentAuditListener {

    private final AuditService auditService;

    @EventListener
    public void on(CheckoutCompleted event) {
        // Audit the aggregated session total (issue #350) so bulk checkouts
        // record the full charge rather than the first line item's amount.
        String total = formatMajorUnits(event.totalAmountCents());
        auditService.logAction(
                "PAYMENT",
                event.paymentId(),
                "CHECKOUT_COMPLETED",
                event.userId(),
                null,
                "Stripe session " + event.stripeSessionId() + " completed"
                        + " (" + event.purpose() + ", " + event.currency() + " " + total + ")"
                        + " [eventId=" + event.eventId() + "]");
        log.debug("PaymentAuditListener recorded CheckoutCompleted paymentId={}",
                event.paymentId());
    }

    private static String formatMajorUnits(Integer amountCents) {
        if (amountCents == null) {
            return "0.00";
        }
        return java.math.BigDecimal.valueOf(amountCents)
                .movePointLeft(2)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .toPlainString();
    }

    @EventListener
    public void on(PaymentFulfilled event) {
        auditService.logAction(
                "PAYMENT",
                event.paymentId(),
                "FULFILLED",
                event.userId(),
                null,
                "Payment fulfilled (" + event.paymentType() + "): "
                        + event.currency() + " " + (event.amountCents() / 100.0)
                        + (event.targetId() != null ? " targetId=" + event.targetId() : "")
                        + " [eventId=" + event.eventId() + "]");
        log.debug("PaymentAuditListener recorded PaymentFulfilled paymentId={}",
                event.paymentId());
    }
}
