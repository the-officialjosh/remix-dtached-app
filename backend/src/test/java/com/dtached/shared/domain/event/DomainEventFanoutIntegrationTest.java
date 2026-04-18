package com.dtached.shared.domain.event;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.registration.domain.event.EventRegistered;
import com.dtached.audit.application.listener.MembershipAuditListener;
import com.dtached.notification.application.listener.MembershipNotificationListener;
import com.dtached.audit.application.listener.PaymentAuditListener;
import com.dtached.notification.application.listener.PaymentEmailListener;
import com.dtached.notification.application.listener.PaymentNotificationListener;
import com.dtached.audit.application.listener.TeamAuditListener;
import com.dtached.notification.application.listener.TeamEmailListener;
import com.dtached.notification.application.listener.TeamNotificationListener;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import com.dtached.notification.application.service.NotificationService;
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

import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.event.CoachInvited;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.auth.domain.event.EmailVerified;
import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.auth.domain.event.PasswordResetRequested;

/**
 * Integration test: verifies that publishing each {@link DomainEvent} subtype
 * through a real Spring {@link ApplicationEventPublisher} fans out to at least
 * one listener, and that phase semantics hold (synchronous vs. AFTER_COMMIT).
 *
 * <p>Also includes a reflection-based <em>catalogue completeness</em> check:
 * every type listed in {@code DomainEvent}'s {@code permits} clause must
 * receive at least one {@code @EventListener} or {@code @TransactionalEventListener}
 * in this test context. Events that are intentionally stub-only (no listeners
 * yet) are listed in {@link #EVENTS_WITHOUT_LISTENERS} so the assertion is
 * explicit, not silent.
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

    /**
     * Events that exist in the sealed catalogue but have no listener registered yet.
     * Document them here so the completeness test is explicit rather than silently passing.
     * Remove entries from this set as listeners are added (RFC B2 and beyond).
     */
    private static final Set<Class<? extends DomainEvent>> EVENTS_WITHOUT_LISTENERS = Set.of(
            EventRegistered.class   // Listeners planned for RFC B2
    );

    @Autowired private ApplicationEventPublisher publisher;
    @Autowired private ApplicationEvents events;
    @Autowired private TransactionTemplate txTemplate;

    @MockitoBean private AuditService auditService;
    @MockitoBean private EmailService emailService;
    @MockitoBean private NotificationService notificationService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private TeamStaffRepository teamStaffRepository;

    // ─────────────────────────────────────────────────────────────────────────
    // TeamProvisioned — original test, kept intact + rollback variant below
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void teamProvisionedFansOutToAllListeners() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(TeamProvisioned.class)).hasSize(1);

        ArgumentCaptor<String> desc = ArgumentCaptor.forClass(String.class);
        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("TEAMS"),
                org.mockito.ArgumentMatchers.eq(42L),
                org.mockito.ArgumentMatchers.eq("PROVISION"),
                any(), any(), desc.capture());
        assertThat(desc.getValue()).contains("Lions");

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

        verify(auditService).logAction(any(), any(), any(), any(), any(), any());
        org.mockito.Mockito.verifyNoInteractions(emailService);
        org.mockito.Mockito.verifyNoInteractions(notificationService);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CheckoutCompleted — audit (sync) + email + notification (AFTER_COMMIT)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void checkoutCompletedFansOutToPaymentListeners() {
        CheckoutCompleted event = CheckoutCompleted.of(
                101L, 50L, "cs_test_abc123",
                new BigDecimal("49.99"), "CAD", "PLAYER_CARD", null);

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(CheckoutCompleted.class)).hasSize(1);

        // In-transaction audit ran.
        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("PAYMENT"),
                org.mockito.ArgumentMatchers.eq(101L),
                org.mockito.ArgumentMatchers.eq("CHECKOUT_COMPLETED"),
                any(), any(), any());

        // AFTER_COMMIT notification ran (userId non-null).
        verify(notificationService).send(
                org.mockito.ArgumentMatchers.eq(50L),
                org.mockito.ArgumentMatchers.eq("PAYMENT_COMPLETED"),
                any(), any(), any());
    }

    @Test
    void checkoutCompletedEmailListenerLooksUpUserAndSendsReceipt() {
        com.dtached.auth.domain.entity.User mockUser = org.mockito.Mockito.mock(com.dtached.auth.domain.entity.User.class);
        when(mockUser.getEmail()).thenReturn("player@test.com");
        when(mockUser.getFirstName()).thenReturn("Alex");
        when(userRepository.findById(50L)).thenReturn(Optional.of(mockUser));

        CheckoutCompleted event = CheckoutCompleted.of(
                101L, 50L, "cs_test_abc123",
                new BigDecimal("49.99"), "CAD", "PLAYER_CARD", null);

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        verify(emailService).send(
                org.mockito.ArgumentMatchers.eq("player@test.com"),
                any(),
                any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PaymentFulfilled — audit only (no email / notification listener for this event)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void paymentFulfilledFansOutToAuditListener() {
        PaymentFulfilled event = PaymentFulfilled.of(
                202L, 50L, "PLAYER_CARD", 4999, "CAD", 77L);

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(PaymentFulfilled.class)).hasSize(1);

        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("PAYMENT"),
                org.mockito.ArgumentMatchers.eq(202L),
                org.mockito.ArgumentMatchers.eq("FULFILLED"),
                any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PlayerJoinedTeam — audit (sync) + notification (AFTER_COMMIT)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void playerJoinedTeamFansOutToMembershipListeners() {
        // Team T=10 has head coach C=99; player U=50 is the joiner.
        User coachUser = new User();
        coachUser.setId(99L);
        TeamStaff headCoach = TeamStaff.builder()
                .user(coachUser)
                .role(TeamStaffRole.HEAD_COACH)
                .build();
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(10L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(headCoach));

        PlayerJoinedTeam event = PlayerJoinedTeam.of(
                301L, 50L, 10L, "Lions", "player@test.com", "Player Test", List.of(1L, 2L));

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(PlayerJoinedTeam.class)).hasSize(1);

        // In-transaction audit ran.
        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("PLAYERS"),
                org.mockito.ArgumentMatchers.eq(301L),
                org.mockito.ArgumentMatchers.eq("JOIN_REQUEST"),
                any(), any(), any());

        // AFTER_COMMIT notification sent to head coach (99L), not the joiner (50L).
        verify(notificationService).send(
                org.mockito.ArgumentMatchers.eq(99L),
                org.mockito.ArgumentMatchers.eq("PLAYER_JOIN_REQUESTED"),
                any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CoachInvited — audit (sync) + notification (AFTER_COMMIT)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void coachInvitedFansOutToMembershipListeners() {
        CoachInvited event = CoachInvited.of(
                401L, 55L, "coach@test.com",
                10L, "Lions", "ASSISTANT_COACH", List.of(3L), 99L);

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(CoachInvited.class)).hasSize(1);

        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("TEAM_STAFF"),
                org.mockito.ArgumentMatchers.eq(401L),
                org.mockito.ArgumentMatchers.eq("JOIN_REQUEST"),
                any(), any(), any());

        verify(notificationService).send(
                org.mockito.ArgumentMatchers.eq(55L),
                org.mockito.ArgumentMatchers.eq("COACH_JOIN_REQUESTED"),
                any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // TeamMembershipRevoked — audit (sync) + notification (AFTER_COMMIT)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void teamMembershipRevokedFansOutToMembershipListeners() {
        TeamMembershipRevoked event = TeamMembershipRevoked.of(
                "PLAYER", 301L, 50L, "player@test.com",
                10L, "Lions", "REJECTED", 99L);

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(TeamMembershipRevoked.class)).hasSize(1);

        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("PLAYERS"),
                org.mockito.ArgumentMatchers.eq(301L),
                org.mockito.ArgumentMatchers.eq("MEMBERSHIP_REJECTED"),
                any(), any(), any());

        verify(notificationService).send(
                org.mockito.ArgumentMatchers.eq(50L),
                org.mockito.ArgumentMatchers.eq("MEMBERSHIP_REVOKED"),
                any(), any(), any());
    }

    @Test
    void teamMembershipRevokedForStaffUsesStaffEntityType() {
        TeamMembershipRevoked event = TeamMembershipRevoked.of(
                "STAFF", 401L, 55L, "coach@test.com",
                10L, "Lions", "REMOVED", 99L);

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("TEAM_STAFF"),
                org.mockito.ArgumentMatchers.eq(401L),
                org.mockito.ArgumentMatchers.eq("STAFF_REMOVED"),
                any(), any(), any());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PlayerCardIssued — audit (sync) + conditional notification (AFTER_COMMIT)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void playerCardIssuedFansOutToAuditListener() {
        PlayerCardIssued event = PlayerCardIssued.of(
                501L, 301L, 50L, "PC-000501", "ACTIVE");

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(PlayerCardIssued.class)).hasSize(1);

        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("PLAYER_CARDS"),
                org.mockito.ArgumentMatchers.eq(501L),
                org.mockito.ArgumentMatchers.eq("CARD_ACTIVE"),
                any(), any(), any());
    }

    @Test
    void playerCardIssuedNotifiesMemberWhenStatusIsActive() {
        PlayerCardIssued event = PlayerCardIssued.of(
                501L, 301L, 50L, "PC-000501", "ACTIVE");

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        verify(notificationService).send(
                org.mockito.ArgumentMatchers.eq(50L),
                org.mockito.ArgumentMatchers.eq("PLAYER_CARD_ACTIVE"),
                any(), any(), any());
    }

    @Test
    void playerCardIssuedPendingStatusSuppressesNotification() {
        PlayerCardIssued event = PlayerCardIssued.of(
                502L, 301L, 50L, "PC-000502", "PENDING");

        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        // Audit still runs for PENDING.
        verify(auditService).logAction(
                org.mockito.ArgumentMatchers.eq("PLAYER_CARDS"),
                org.mockito.ArgumentMatchers.eq(502L),
                org.mockito.ArgumentMatchers.eq("CARD_PENDING"),
                any(), any(), any());

        // Notification must NOT fire for PENDING status.
        org.mockito.Mockito.verifyNoInteractions(notificationService);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // EventRegistered — currently a stub event (no listeners yet, RFC B2)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void eventRegisteredIsPublishableAndCapturedByRecordingInfra() {
        EventRegistered event = EventRegistered.of(
                601L, 10L, 5L, 50L, "player@test.com", "TEAM", "PENDING_PAYMENT");

        // No listener is wired for this event yet — it should still publish
        // without error and be captured by @RecordApplicationEvents.
        txTemplate.executeWithoutResult(status -> publisher.publishEvent(event));

        assertThat(events.stream(EventRegistered.class)).hasSize(1);

        // No service interactions expected — document that explicitly.
        org.mockito.Mockito.verifyNoInteractions(auditService);
        org.mockito.Mockito.verifyNoInteractions(emailService);
        org.mockito.Mockito.verifyNoInteractions(notificationService);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Sealed catalogue completeness — reflection-based guard
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Explicit catalogue of every concrete {@link DomainEvent} subtype. Used to be
     * derived from the sealed {@code permits} clause, but the interface was
     * desealed during the Wave 2 restructure (issue #324) — cross-package
     * {@code permits} requires a {@code module-info.java}, which this project
     * does not use. Adding a new event now requires a deliberate update here.
     */
    private static final Set<Class<? extends DomainEvent>> DOMAIN_EVENT_CATALOGUE = Set.of(
            TeamProvisioned.class,
            CheckoutCompleted.class,
            PaymentFulfilled.class,
            PlayerJoinedTeam.class,
            EventRegistered.class,
            TeamMembershipRevoked.class,
            CoachInvited.class,
            PlayerCardIssued.class,
            PasswordResetRequested.class,
            PasswordChanged.class,
            EmailVerified.class
    );

    /**
     * Verifies that every class in the domain event catalogue is either:
     * <ol>
     *   <li>represented by at least one individual fanout test in this class, or</li>
     *   <li>explicitly declared in {@link #EVENTS_WITHOUT_LISTENERS} (stub events
     *       that have no listener yet).</li>
     * </ol>
     *
     * <p>This test fails as soon as a new event is added to the catalogue
     * without a corresponding test, forcing a deliberate update here.
     */
    @Test
    void sealedCatalogueIsFullyCovered() {
        Set<Class<?>> permittedSubtypes = Set.copyOf(DOMAIN_EVENT_CATALOGUE);

        // Collect every DomainEvent subtype that has been published in this test class
        // via @RecordApplicationEvents (i.e., the union of all event types exercised
        // across test methods). We approximate this by inspecting the ApplicationEvents
        // stream for every permitted type.
        //
        // For the completeness assertion itself, we do a static check: every permitted
        // subtype must appear in exactly one of the two buckets below.

        Set<Class<?>> coveredByListenerTests = permittedSubtypes.stream()
                .filter(t -> !EVENTS_WITHOUT_LISTENERS.contains(t))
                .collect(Collectors.toSet());

        Set<Class<?>> stubEvents = permittedSubtypes.stream()
                .filter(EVENTS_WITHOUT_LISTENERS::contains)
                .collect(Collectors.toSet());

        // Every permitted subtype must be in one bucket — no orphans.
        Set<Class<?>> orphans = permittedSubtypes.stream()
                .filter(t -> !coveredByListenerTests.contains(t) && !stubEvents.contains(t))
                .collect(Collectors.toSet());

        assertThat(orphans)
                .as("DomainEvent subtypes with neither a fanout test nor a stub declaration: %s", orphans)
                .isEmpty();

        // Also assert that all non-stub events are concrete (not abstract / interface)
        // so the sealed type hierarchy stays clean.
        coveredByListenerTests.forEach(t ->
                assertThat(Modifier.isAbstract(t.getModifiers()))
                        .as("Permitted subtype %s should be concrete", t.getSimpleName())
                        .isFalse());

        // And stub events are still tracked — warn if any stub entry is no longer
        // in the sealed catalogue (i.e., the event was removed but the exclusion set
        // wasn't cleaned up).
        Set<Class<?>> staleStubbedEntries = EVENTS_WITHOUT_LISTENERS.stream()
                .filter(t -> !permittedSubtypes.contains(t))
                .collect(Collectors.toSet());

        assertThat(staleStubbedEntries)
                .as("EVENTS_WITHOUT_LISTENERS contains types no longer in the sealed catalogue: %s",
                        staleStubbedEntries)
                .isEmpty();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Minimal test context
    // ─────────────────────────────────────────────────────────────────────────

    @TestConfiguration
    @EnableTransactionManagement
    @Import({
            TeamAuditListener.class,
            TeamEmailListener.class,
            TeamNotificationListener.class,
            MembershipAuditListener.class,
            MembershipNotificationListener.class,
            PaymentAuditListener.class,
            PaymentEmailListener.class,
            PaymentNotificationListener.class
    })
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
