package com.dtached.audit.application.listener;

import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.audit.application.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * In-transaction audit for {@link PasswordChanged}.
 *
 * <p>This listener is intentionally <b>synchronous</b> and uses
 * {@link EventListener} — not {@code @TransactionalEventListener} — so it
 * runs inside the caller's transaction.  If the audit write fails the whole
 * transaction rolls back, which is exactly the desired behaviour: a password
 * change without an audit row violates the platform invariant.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordChangedAuditListener {

    private final AuditService auditService;

    @EventListener
    public void on(PasswordChanged event) {
        auditService.logAction(
                "USERS",
                event.userId(),
                "PASSWORD_CHANGED",
                event.userId(),
                null,
                "Password changed via " + event.source()
                        + " [eventId=" + event.eventId() + "]");
        log.debug("PasswordChangedAuditListener recorded PasswordChanged userId={} source={}",
                event.userId(), event.source());
    }
}
