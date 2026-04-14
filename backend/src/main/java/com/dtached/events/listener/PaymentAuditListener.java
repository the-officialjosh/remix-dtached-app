package com.dtached.events.listener;

import com.dtached.events.CheckoutCompleted;
import com.dtached.events.PaymentFulfilled;
import com.dtached.service.AuditService;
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
        auditService.logAction(
                "PAYMENT",
                event.paymentId(),
                "CHECKOUT_COMPLETED",
                event.userId(),
                null,
                "Stripe session " + event.stripeSessionId() + " completed"
                        + " (" + event.purpose() + ", " + event.currency() + " " + event.amount() + ")"
                        + " [eventId=" + event.eventId() + "]");
        log.debug("PaymentAuditListener recorded CheckoutCompleted paymentId={}",
                event.paymentId());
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
