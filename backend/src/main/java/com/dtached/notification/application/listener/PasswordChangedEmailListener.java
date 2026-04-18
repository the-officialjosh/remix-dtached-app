package com.dtached.notification.application.listener;

import com.dtached.auth.domain.event.PasswordChanged;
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
 * Sends the "your password was changed" security notification after the
 * password hash write has committed.
 *
 * <p><b>Phase = AFTER_COMMIT + Async.</b> A failed email must not roll back
 * the password change — users may not complete the flow if the change is
 * not persisted. The async flag keeps the HTTP response fast.
 *
 * <p>Resilience4j retries up to 3 times with exponential back-off before
 * invoking {@link #recordEmailFailure} as the final fallback.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordChangedEmailListener {

    private final EmailService emailService;
    private final AuditService auditService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "recordEmailFailure")
    public void on(PasswordChanged event) {
        emailService.sendPasswordChangedEmail(event.email(), event.firstName());
        log.debug("PasswordChangedEmailListener sent notification for userId={} source={} eventId={}",
                event.userId(), event.source(), event.eventId());
    }

    @SuppressWarnings("unused")
    private void recordEmailFailure(PasswordChanged event, Exception ex) {
        log.error("Failed to send password-changed email after retries for userId={} eventId={}: {}",
                event.userId(), event.eventId(), ex.getMessage(), ex);
        auditService.logAction("USERS", event.userId(), "EMAIL_FAILED", null, null,
                "Failed to send password-changed notification for event " + event.eventId()
                + ": " + ex.getMessage());
    }
}
