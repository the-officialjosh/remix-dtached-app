package com.dtached.notification.application.listener;

import com.dtached.team.domain.event.TeamProvisioned;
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
 * Sends the head-coach welcome email after a team is provisioned.
 *
 * <p><b>Phase = AFTER_COMMIT + Async.</b> An SMTP round-trip inside the
 * provisioning transaction would hold the DB connection open for the
 * duration of Postmark's response. Worse, a mail-provider outage would
 * fail the whole team creation. This listener is therefore explicitly
 * <i>after commit</i> (so the team row is durable when we email) and
 * <i>async</i> (so the webhook/HTTP call returning to the admin caller
 * does not wait on email delivery).
 *
 * <p>Resilience4j retries up to 3 times with exponential back-off before
 * invoking {@link #recordTeamEmailFailure} as the final fallback, which
 * writes an {@code EMAIL_FAILED} audit row so the failure is observable.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TeamEmailListener {

    private final EmailService emailService;
    private final AuditService auditService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "recordTeamEmailFailure")
    public void on(TeamProvisioned event) {
        emailService.sendTeamProvisioningEmail(
                event.coachEmail(),
                event.teamName(),
                event.teamTag(),
                event.coachTempPassword());
        log.debug("TeamEmailListener delivered welcome email for teamId={} eventId={}",
                event.teamId(), event.eventId());
    }

    private void recordTeamEmailFailure(TeamProvisioned event, Exception ex) {
        log.error("Failed to send team welcome email after retries for teamId={} coachEmail={} eventId={}: {}",
                event.teamId(), event.coachEmail(), event.eventId(), ex.getMessage(), ex);
        auditService.logAction("TEAMS", event.teamId(), "EMAIL_FAILED", null, null,
                "Failed to send team provisioning email to " + event.coachEmail()
                + " for event " + event.eventId() + ": " + ex.getMessage());
    }
}
