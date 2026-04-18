package com.dtached.notification.application.listener;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.notification.application.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * AFTER_COMMIT async listener that sends the customer-facing in-app
 * notification when their payment succeeds.
 *
 * <p>We attach to {@link CheckoutCompleted} (one per session) rather than
 * {@link PaymentFulfilled} (potentially many per session) so bulk-checkout
 * customers receive a single "payment successful" bubble instead of one per
 * line item.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentNotificationListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(CheckoutCompleted event) {
        if (event.userId() == null) {
            return; // Legacy / system payments with no user — nothing to notify.
        }
        try {
            // Render the summed session total (issue #350) so bulk checkouts
            // surface the full charge rather than just the primary row's
            // amount in the notification body.
            String total = formatMajorUnits(event.totalAmountCents());
            notificationService.send(
                    event.userId(),
                    "PAYMENT_COMPLETED",
                    "Payment successful",
                    "Your " + event.purpose() + " payment of " + event.currency() + " "
                            + total + " was successful.",
                    null);
            log.debug("PaymentNotificationListener sent for paymentId={} eventId={}",
                    event.paymentId(), event.eventId());
        } catch (Exception ex) {
            log.error("Failed to send payment-completed notification for paymentId={} eventId={}: {}",
                    event.paymentId(), event.eventId(), ex.getMessage(), ex);
        }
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
}
