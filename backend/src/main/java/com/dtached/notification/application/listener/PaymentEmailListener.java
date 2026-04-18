package com.dtached.notification.application.listener;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * AFTER_COMMIT async receipt email for a completed checkout. Attaches to
 * {@link CheckoutCompleted} so bulk sessions produce a single receipt rather
 * than one per line item.
 *
 * <p>Looks up the customer email from {@link UserRepository} — the event
 * itself deliberately does not carry it (events are identifiers / ids, not
 * snapshots of denormalised user data).
 *
 * <p>Resilience4j retries up to 3 times with exponential back-off before
 * invoking {@link #recordPaymentEmailFailure} as the final fallback, which
 * writes an {@code EMAIL_FAILED} audit row so the failure is observable.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEmailListener {

    private final EmailService emailService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "recordPaymentEmailFailure")
    public void on(CheckoutCompleted event) {
        if (event.userId() == null) {
            return;
        }
        userRepository.findById(event.userId()).ifPresent(user -> {
            String subject = "Your Dtached payment receipt";
            String body = buildReceiptHtml(event, user.getFirstName());
            emailService.send(user.getEmail(), subject, body);
        });
        log.debug("PaymentEmailListener sent receipt for paymentId={} eventId={}",
                event.paymentId(), event.eventId());
    }

    private void recordPaymentEmailFailure(CheckoutCompleted event, Exception ex) {
        log.error("Failed to send payment receipt email after retries for paymentId={} eventId={}: {}",
                event.paymentId(), event.eventId(), ex.getMessage(), ex);
        auditService.logAction("PAYMENTS", event.paymentId(), "EMAIL_FAILED", null, null,
                "Failed to send payment receipt email for event " + event.eventId()
                + ": " + ex.getMessage());
    }

    private String buildReceiptHtml(CheckoutCompleted event, String firstName) {
        String greeting = (firstName == null || firstName.isBlank()) ? "Hi there" : "Hi " + firstName;
        // Render the summed session total (issue #350) so bulk checkouts show
        // the full charge rather than just the primary row's amount.
        String total = formatMajorUnits(event.totalAmountCents());
        return "<div style=\"font-family:Inter,sans-serif;max-width:500px;margin:auto;padding:30px;"
                + "background:#111;color:#fff;border-radius:16px\">"
                + "<h2>Payment receipt</h2>"
                + "<p>" + greeting + ",</p>"
                + "<p>Your " + event.purpose() + " payment of <strong>"
                + event.currency() + " " + total + "</strong> was received.</p>"
                + "<p style=\"color:#666;font-size:12px\">Session " + event.stripeSessionId() + "</p>"
                + "</div>";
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
