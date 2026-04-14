package com.dtached.events.listener;

import com.dtached.events.TeamProvisioned;
import com.dtached.service.EmailService;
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
 * <p>Exceptions are caught and logged — they must never propagate back
 * into the event-publishing thread.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TeamEmailListener {

    private final EmailService emailService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(TeamProvisioned event) {
        try {
            emailService.sendTeamProvisioningEmail(
                    event.coachEmail(),
                    event.teamName(),
                    event.teamTag(),
                    event.coachTempPassword());
            log.debug("TeamEmailListener delivered welcome email for teamId={} eventId={}",
                    event.teamId(), event.eventId());
        } catch (Exception ex) {
            // Swallow: a failed email must not roll back or leak to the
            // publisher thread. Retries (if any) belong to a dedicated
            // Resilience4j policy or an outbox worker, not here.
            log.error("Failed to send team welcome email for teamId={} coachEmail={} eventId={}: {}",
                    event.teamId(), event.coachEmail(), event.eventId(), ex.getMessage(), ex);
        }
    }
}
