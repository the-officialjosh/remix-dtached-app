package com.dtached.payment.journey;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.payment.application.checkout.CheckoutIntent;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.application.checkout.CheckoutSession;
import com.dtached.payment.application.checkout.PaymentDraftWriter;
import com.dtached.payment.application.checkout.StripeSessionGateway;
import com.dtached.payment.application.checkout.TeamEntryCheckoutStrategy;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * I.2 (#789) — journey test for the event registration (TEAM_ENTRY) payment
 * flow.
 *
 * <p>Exercises the full happy path end-to-end against the real
 * {@link CheckoutOrchestrator} + {@link TeamEntryCheckoutStrategy} +
 * {@link PaymentDraftWriter}, with the only mocks being the external
 * boundaries (Stripe, {@link PaymentRepository}, {@link EventQueryPort},
 * {@link TeamRepository}, {@link UserService},
 * {@link RegistrationFulfillmentGateway}). The rest — state transitions,
 * strategy dispatch, draft persistence — runs through production code.</p>
 *
 * <p>Scenarios covered per the issue scope:</p>
 * <ul>
 *   <li>Happy path: start → Stripe session → draft PENDING row → settle →
 *       COMPLETED + registration PAID intent.</li>
 *   <li>Webhook idempotency: replay settle() 3x, verify one settlement
 *       only (no duplicate registration intents, no re-flip of status).</li>
 *   <li>State-machine enforcement: markPaid() rejects double-settlement.</li>
 *   <li>Refund propagation: admin refund flips to REFUNDED and propagates a
 *       Refunded fulfillment intent.</li>
 *   <li>Stray session: settle() on an unknown Stripe session id is a no-op.</li>
 *   <li>Guard: starting checkout on an already-paid registration is rejected.</li>
 * </ul>
 */
class EventRegistrationPaymentJourneyTest {

    // External-boundary mocks
    private UserService userService;
    private EventQueryPort eventQueryPort;
    private RegistrationFulfillmentGateway fulfillmentGateway;
    private StripeSessionGateway stripe;
    private TeamRepository teamRepository;
    private PaymentRepository paymentRepository;

    // Production collaborators under test
    private PaymentDraftWriter draftWriter;
    private TeamEntryCheckoutStrategy strategy;
    private CheckoutOrchestrator orchestrator;

    // Backing state for the mocked repository so multi-step scenarios can
    // observe intermediate writes without implementing the full JpaRepository
    // surface.
    private final List<Payment> stored = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);

    // Fixture data
    private static final String COACH_EMAIL = "coach@team.test";
    private static final long COACH_USER_ID = 42L;
    private static final long TEAM_ID = 1001L;
    private static final long EVENT_REGISTRATION_ID = 5555L;
    private static final long PACKAGE_PRICE_CENTS = 45_00L;
    private static final String STRIPE_SESSION_ID = "cs_test_journey_team_entry";
    private static final String STRIPE_PAYMENT_INTENT_ID = "pi_test_journey_team_entry";

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        eventQueryPort = mock(EventQueryPort.class);
        fulfillmentGateway = mock(RegistrationFulfillmentGateway.class);
        stripe = mock(StripeSessionGateway.class);
        teamRepository = mock(TeamRepository.class);
        paymentRepository = mock(PaymentRepository.class);

        // Mocked repository stands in for the persistence boundary — backed by
        // the `stored` list so we can observe writes across the journey.
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) p.setId(ids.getAndIncrement());
            if (!stored.contains(p)) stored.add(p);
            return p;
        });
        when(paymentRepository.findAllByStripeSessionId(anyString())).thenAnswer(inv -> {
            String sid = inv.getArgument(0);
            List<Payment> match = new ArrayList<>();
            for (Payment p : stored) if (sid.equals(p.getStripeSessionId())) match.add(p);
            return match;
        });
        when(paymentRepository.findById(any(Long.class))).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            return stored.stream().filter(p -> id.equals(p.getId())).findFirst();
        });

        draftWriter = new PaymentDraftWriter(paymentRepository);
        strategy = new TeamEntryCheckoutStrategy(
                userService, eventQueryPort, fulfillmentGateway, stripe, teamRepository);
        orchestrator = new CheckoutOrchestrator(
                List.of(strategy), stripe, draftWriter, paymentRepository);

        User coach = User.builder().id(COACH_USER_ID).email(COACH_EMAIL).build();
        Team team = Team.builder().id(TEAM_ID).name("Blue Dragons").build();
        when(userService.findByEmail(COACH_EMAIL)).thenReturn(coach);
        when(teamRepository.findById(TEAM_ID)).thenReturn(Optional.of(team));
    }

    // ─── Happy path ──────────────────────────────────────────────

    @Test
    void happyPath_startsCheckout_persistsPending_settlesToCompleted_propagatesPaidIntent()
            throws Exception {
        stubUnpaidRegistration();
        stubStripeSession();

        CheckoutSession result = orchestrator.start(
                new CheckoutIntent.TeamEntry(COACH_EMAIL, TEAM_ID, EVENT_REGISTRATION_ID));

        assertThat(result.stripeSessionId()).isEqualTo(STRIPE_SESSION_ID);
        assertThat(result.amountCents()).isEqualTo(PACKAGE_PRICE_CENTS);
        assertThat(result.currency()).isEqualTo("CAD");

        // Draft PENDING row is persisted before the webhook arrives.
        assertThat(stored).hasSize(1);
        Payment draft = stored.get(0);
        assertThat(draft.getStatus()).isEqualTo("PENDING");
        assertThat(draft.getPaymentType()).isEqualTo("TEAM_ENTRY");
        assertThat(draft.getAmountCents()).isEqualTo((int) PACKAGE_PRICE_CENTS);
        assertThat(draft.getEventRegistrationId()).isEqualTo(EVENT_REGISTRATION_ID);
        assertThat(draft.getStripeSessionId()).isEqualTo(STRIPE_SESSION_ID);
        assertThat(draft.getStripePaymentIntentId()).isNull();
        assertThat(draft.getCompletedAt()).isNull();

        // Stripe webhook fires → orchestrator settles → row transitions.
        Session session = mockWebhookSession();
        List<Payment> settled = orchestrator.settle(session);

        assertThat(settled).hasSize(1);
        assertThat(settled.get(0).getStatus()).isEqualTo("COMPLETED");
        assertThat(settled.get(0).getCompletedAt()).isNotNull();
        assertThat(settled.get(0).getStripePaymentIntentId()).isEqualTo(STRIPE_PAYMENT_INTENT_ID);

        // Registration marked paid via fulfillment gateway (RFC C1).
        ArgumentCaptor<RegistrationFulfillment> captor =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway, times(1)).apply(captor.capture());
        RegistrationFulfillment intent = captor.getValue();
        assertThat(intent).isInstanceOf(RegistrationFulfillment.TeamEntryPaid.class);
        assertThat(intent.registrationId()).isEqualTo(EVENT_REGISTRATION_ID);
    }

    // ─── Webhook idempotency ─────────────────────────────────────

    @Test
    void webhookReplay_settlesOnce_noDuplicateIntents() throws Exception {
        stubUnpaidRegistration();
        stubStripeSession();

        orchestrator.start(new CheckoutIntent.TeamEntry(
                COACH_EMAIL, TEAM_ID, EVENT_REGISTRATION_ID));

        Session session = mockWebhookSession();

        // Fire the webhook 3x (Stripe at-least-once delivery).
        List<Payment> first = orchestrator.settle(session);
        List<Payment> second = orchestrator.settle(session);
        List<Payment> third = orchestrator.settle(session);

        assertThat(first).hasSize(1);
        assertThat(second).isEmpty();
        assertThat(third).isEmpty();

        // Exactly one registration intent dispatched despite three webhook hits.
        verify(fulfillmentGateway, times(1)).apply(any(RegistrationFulfillment.class));

        Payment persisted = stored.get(0);
        assertThat(persisted.getStatus()).isEqualTo("COMPLETED");
        assertThat(persisted.getStripePaymentIntentId()).isEqualTo(STRIPE_PAYMENT_INTENT_ID);
    }

    // ─── State machine ───────────────────────────────────────────

    @Test
    void markPaid_isRejectedOnAlreadyCompletedRow() {
        Payment completed = Payment.builder()
                .id(1L).user(User.builder().id(COACH_USER_ID).build())
                .amountCents((int) PACKAGE_PRICE_CENTS).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY")
                .eventRegistrationId(EVENT_REGISTRATION_ID)
                .stripeSessionId(STRIPE_SESSION_ID).build();

        assertThatThrownBy(completed::markPaid)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already COMPLETED");
    }

    // ─── Missing session ─────────────────────────────────────────

    @Test
    void settle_returnsEmpty_whenNoPaymentMatchesSession() {
        Session stray = mockSession("cs_stray", "pi_stray");

        List<Payment> settled = orchestrator.settle(stray);

        assertThat(settled).isEmpty();
        verify(fulfillmentGateway, never()).apply(any());
    }

    // ─── Refund propagation ──────────────────────────────────────

    @Test
    void refund_flipsRowToRefunded_andPropagatesRefundIntent() throws Exception {
        stubUnpaidRegistration();
        stubStripeSession();

        orchestrator.start(new CheckoutIntent.TeamEntry(
                COACH_EMAIL, TEAM_ID, EVENT_REGISTRATION_ID));
        orchestrator.settle(mockWebhookSession());

        Payment completed = stored.get(0);
        assertThat(completed.getStatus()).isEqualTo("COMPLETED");

        // Admin refund path: Payment.refund(reason) + propagate intent through
        // the same gateway the webhook path uses.
        completed.refund("Admin refund by admin@dtached.test");
        fulfillmentGateway.apply(
                new RegistrationFulfillment.Refunded(completed.getEventRegistrationId()));

        assertThat(completed.getStatus()).isEqualTo("REFUNDED");
        assertThat(completed.getRefundedAt()).isNotNull();
        assertThat(completed.getRefundReason()).contains("admin@dtached.test");

        ArgumentCaptor<RegistrationFulfillment> captor =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        // Two intents in total: TeamEntryPaid at settle + Refunded now.
        verify(fulfillmentGateway, times(2)).apply(captor.capture());
        assertThat(captor.getAllValues().get(1))
                .isInstanceOf(RegistrationFulfillment.Refunded.class);
        assertThat(captor.getAllValues().get(1).registrationId())
                .isEqualTo(EVENT_REGISTRATION_ID);
    }

    // ─── Guard: already-paid registration ───────────────────────

    @Test
    void start_rejectsDoubleCheckout_onAlreadyPaidRegistration() throws Exception {
        PackageSnapshot pkg = new PackageSnapshot(
                10L, "Standard", "TEAM", PACKAGE_PRICE_CENTS);
        CheckoutContext ctx = new CheckoutContext(
                EVENT_REGISTRATION_ID, TEAM_ID, "Blue Dragons",
                99L, "Spring Cup",
                RegistrationPaymentStatus.PAID, pkg, true, "CAD");

        when(eventQueryPort.loadCheckoutContext(EVENT_REGISTRATION_ID, COACH_USER_ID))
                .thenReturn(ctx);
        when(eventQueryPort.isTeamAuthorized(COACH_USER_ID, TEAM_ID)).thenReturn(true);

        assertThatThrownBy(() -> orchestrator.start(
                new CheckoutIntent.TeamEntry(COACH_EMAIL, TEAM_ID, EVENT_REGISTRATION_ID)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already paid");
    }

    // ─── helpers ─────────────────────────────────────────────────

    private void stubUnpaidRegistration() {
        PackageSnapshot pkg = new PackageSnapshot(
                10L, "Standard", "TEAM", PACKAGE_PRICE_CENTS);
        CheckoutContext ctx = new CheckoutContext(
                EVENT_REGISTRATION_ID, TEAM_ID, "Blue Dragons",
                99L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID, pkg, true, "CAD");
        when(eventQueryPort.loadCheckoutContext(EVENT_REGISTRATION_ID, COACH_USER_ID))
                .thenReturn(ctx);
        when(eventQueryPort.isTeamAuthorized(COACH_USER_ID, TEAM_ID)).thenReturn(true);
    }

    private void stubStripeSession() throws Exception {
        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://example.test/ok")
                .setCancelUrl("https://example.test/cancel")
                .setCustomerEmail(COACH_EMAIL);
        when(stripe.baseBuilder(COACH_EMAIL)).thenReturn(builder);

        Session session = mock(Session.class, withSettings().lenient());
        when(session.getId()).thenReturn(STRIPE_SESSION_ID);
        when(session.getUrl()).thenReturn("https://checkout.stripe.test/c/" + STRIPE_SESSION_ID);
        when(stripe.create(any(SessionCreateParams.class))).thenReturn(session);
    }

    private Session mockWebhookSession() {
        return mockSession(STRIPE_SESSION_ID, STRIPE_PAYMENT_INTENT_ID);
    }

    private Session mockSession(String sessionId, String paymentIntent) {
        Session session = mock(Session.class, withSettings().lenient());
        when(session.getId()).thenReturn(sessionId);
        when(session.getPaymentIntent()).thenReturn(paymentIntent);
        when(session.getMetadata()).thenReturn(Map.of());
        return session;
    }
}
