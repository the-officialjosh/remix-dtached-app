package com.dtached.events.listener;

import com.dtached.events.CheckoutCompleted;
import com.dtached.repository.UserRepository;
import com.dtached.service.EmailService;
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
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEmailListener {

    private final EmailService emailService;
    private final UserRepository userRepository;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(CheckoutCompleted event) {
        if (event.userId() == null) {
            return;
        }
        try {
            userRepository.findById(event.userId()).ifPresent(user -> {
                String subject = "Your Dtached payment receipt";
                String body = buildReceiptHtml(event, user.getFirstName());
                emailService.send(user.getEmail(), subject, body);
            });
            log.debug("PaymentEmailListener sent receipt for paymentId={} eventId={}",
                    event.paymentId(), event.eventId());
        } catch (Exception ex) {
            log.error("Failed to send payment receipt email for paymentId={} eventId={}: {}",
                    event.paymentId(), event.eventId(), ex.getMessage(), ex);
        }
    }

    private String buildReceiptHtml(CheckoutCompleted event, String firstName) {
        String greeting = (firstName == null || firstName.isBlank()) ? "Hi there" : "Hi " + firstName;
        return "<div style=\"font-family:Inter,sans-serif;max-width:500px;margin:auto;padding:30px;"
                + "background:#111;color:#fff;border-radius:16px\">"
                + "<h2>Payment receipt</h2>"
                + "<p>" + greeting + ",</p>"
                + "<p>Your " + event.purpose() + " payment of <strong>"
                + event.currency() + " " + event.amount() + "</strong> was received.</p>"
                + "<p style=\"color:#666;font-size:12px\">Session " + event.stripeSessionId() + "</p>"
                + "</div>";
    }
}
