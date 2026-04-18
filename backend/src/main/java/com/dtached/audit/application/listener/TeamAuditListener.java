package com.dtached.audit.application.listener;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.audit.application.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * In-transaction audit for {@link TeamProvisioned}.
 *
 * <p>This listener is intentionally <b>synchronous</b> and uses
 * {@link EventListener} — not {@link org.springframework.transaction.event.TransactionalEventListener} —
 * so it runs inside the provisioning transaction. If the audit write fails,
 * the whole transaction rolls back, which is exactly what we want: the
 * system must never record a provisioned team without its matching audit
 * row.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TeamAuditListener {

    private final AuditService auditService;

    @EventListener
    public void on(TeamProvisioned event) {
        auditService.logAction(
                "TEAMS",
                event.teamId(),
                "PROVISION",
                null,
                null,
                "Provisioned team: " + event.teamName() + " for coach: " + event.coachEmail()
                        + " [eventId=" + event.eventId() + "]");
        log.debug("TeamAuditListener recorded TeamProvisioned for teamId={} eventId={}",
                event.teamId(), event.eventId());
    }
}
