package com.dtached.notification.application.listener;

import com.dtached.auth.domain.event.EmailVerified;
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
 * Sends the welcome email after a user's email address is confirmed.
 *
 * <p><b>Phase = AFTER_COMMIT + Async.</b> The email-confirmed flag must be
 * durable before we send the welcome email, so the listener runs after
 * commit. The async flag keeps the HTTP response fast and decouples SMTP
 * latency from the request.
 *
 * <p>Resilience4j retries up to 3 times with exponential back-off before
 * invoking {@link #recordEmailFailure} as the final fallback, which writes
 * an {@code EMAIL_FAILED} audit row so the failure is observable.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EmailVerifiedListener {

    private final EmailService emailService;
    private final AuditService auditService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "recordEmailFailure")
    public void on(EmailVerified event) {
        emailService.sendWelcomeEmail(event.email(), event.firstName(), null);
        log.debug("EmailVerifiedListener sent welcome email for userId={} eventId={}",
                event.userId(), event.eventId());
    }

    @SuppressWarnings("unused")
    private void recordEmailFailure(EmailVerified event, Exception ex) {
        log.error("Failed to send welcome email after retries for userId={} eventId={}: {}",
                event.userId(), event.eventId(), ex.getMessage(), ex);
        auditService.logAction("USERS", event.userId(), "EMAIL_FAILED", null, null,
                "Failed to send welcome email for event " + event.eventId()
                + ": " + ex.getMessage());
    }
}
