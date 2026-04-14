package com.dtached.events;

import com.dtached.events.listener.TeamAuditListener;
import com.dtached.events.listener.TeamEmailListener;
import com.dtached.events.listener.TeamNotificationListener;
import com.dtached.service.AuditService;
import com.dtached.service.EmailService;
import com.dtached.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.ResourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;


import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

/**
 * Integration test: verifies that publishing a {@link TeamProvisioned} event
 * through a real Spring {@link ApplicationEventPublisher} fans out to every
 * listener in the catalogue and — critically — that phase semantics hold:
 * {@link TeamAuditListener} (synchronous {@code @EventListener}) runs inside
 * the transaction, while {@link TeamEmailListener} and
 * {@link TeamNotificationListener} (transactional {@code AFTER_COMMIT}) run
 * only after commit.
 *
 * <p>Uses Spring's {@code @RecordApplicationEvents} for event capture and
 * {@link TransactionTemplate} to drive transactional scopes without touching
 * JPA / the database.
 */
@ExtendWith(SpringExtension.class)
@SpringJUnitConfig(classes = DomainEventFanoutIntegrationTest.TestCtx.class)
@ActiveProfiles("test")
@RecordApplicationEvents
class DomainEventFanoutIntegrationTest {

    @Autowired private ApplicationEventPublisher publisher;
    @Autowired private ApplicationEvents events;
    @Autowired private TransactionTemplate txTemplate;

    @MockitoBean private AuditService auditService;
    @MockitoBean private EmailService emailService;
    @MockitoBean private NotificationService notificationService;

    @Test
    void teamProvisionedFansOutToAllListeners() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        // Drive the publish inside a real transaction so AFTER_COMMIT listeners fire.
        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(TeamProvisioned.class)).hasSize(1);

        // In-transaction audit ran.
        ArgumentCaptor<String> desc = ArgumentCaptor.forClass(String.class);
        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("TEAMS"),
                org.mockito.ArgumentMatchers.eq(42L),
                org.mockito.ArgumentMatchers.eq("PROVISION"),
                any(), any(), desc.capture());
        assertThat(desc.getValue()).contains("Lions");

        // AFTER_COMMIT async listeners ran (on the publisher thread here because
        // the test context has no @Async executor bound — that is fine: we are
        // validating the phase semantics, not the threading).
        verify(emailService).sendTeamProvisioningEmail(
                "coach@test.com", "Lions", "DTX-ABCDEF", "TempPass1");
        verify(notificationService).send(
                org.mockito.ArgumentMatchers.eq(99L),
                org.mockito.ArgumentMatchers.eq("TEAM_PROVISIONED"),
                any(), any(), any());
    }

    @Test
    void afterCommitListenersDoNotRunWhenTransactionRollsBack() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        txTemplate.executeWithoutResult(status -> {
            publisher.publishEvent(event);
            status.setRollbackOnly();
        });

        // Audit ran (synchronous listener inside the tx) but email / notification
        // must NOT have fired because the transaction rolled back before commit.
        verify(auditService).logAction(any(), any(), any(), any(), any(), any());
        org.mockito.Mockito.verifyNoInteractions(emailService);
        org.mockito.Mockito.verifyNoInteractions(notificationService);
    }

    // ────────────────────────────────────────────────────────────────────
    // Minimal test context: just the listeners under test + mocked
    // downstream services. No JPA / web / security.
    // ────────────────────────────────────────────────────────────────────
    @TestConfiguration
    @EnableTransactionManagement
    @Import({TeamAuditListener.class, TeamEmailListener.class, TeamNotificationListener.class})
    static class TestCtx {

        @Bean
        public TransactionTemplate transactionTemplate(PlatformTransactionManager ptm) {
            return new TransactionTemplate(ptm);
        }

        @Bean
        public PlatformTransactionManager platformTransactionManager() {
            return new InMemoryTxManager();
        }
    }

    /**
     * Tiny in-memory {@link PlatformTransactionManager} adequate for testing
     * transaction phase semantics without touching a database.
     */
    static class InMemoryTxManager
            extends org.springframework.transaction.support.AbstractPlatformTransactionManager
            implements ResourceTransactionManager {
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction, org.springframework.transaction.TransactionDefinition def) { /* noop */ }
        @Override protected void doCommit(org.springframework.transaction.support.DefaultTransactionStatus status) { /* noop */ }
        @Override protected void doRollback(org.springframework.transaction.support.DefaultTransactionStatus status) { /* noop */ }
        @Override public Object getResourceFactory() { return this; }
    }
}
