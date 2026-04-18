package com.dtached.notification.application.listener;

import com.dtached.auth.domain.event.PasswordResetRequested;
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
 * Sends the password-reset link email after the reset token has been committed.
 *
 * <p><b>Phase = AFTER_COMMIT + Async.</b> The token must be durable before we
 * email the link — if the token write rolled back but the email was already
 * sent, the link would 404 on first click.  Running after commit guarantees
 * the token row exists. The async flag keeps the HTTP response fast and
 * decouples SMTP latency from the request.
 *
 * <p>Resilience4j retries up to 3 times with exponential back-off before
 * invoking {@link #recordEmailFailure} as the final fallback, which writes
 * an {@code EMAIL_FAILED} audit row so the failure is observable.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordResetEmailListener {

    private final EmailService emailService;
    private final AuditService auditService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "recordEmailFailure")
    public void on(PasswordResetRequested event) {
        emailService.sendPasswordResetEmail(event.email(), event.firstName(), event.resetToken());
        log.debug("PasswordResetEmailListener sent reset link for userId={} eventId={}",
                event.userId(), event.eventId());
    }

    @SuppressWarnings("unused")
    private void recordEmailFailure(PasswordResetRequested event, Exception ex) {
        log.error("Failed to send password-reset email after retries for userId={} eventId={}: {}",
                event.userId(), event.eventId(), ex.getMessage(), ex);
        auditService.logAction("USERS", event.userId(), "EMAIL_FAILED", null, null,
                "Failed to send password-reset email for event " + event.eventId()
                + ": " + ex.getMessage());
    }
}
