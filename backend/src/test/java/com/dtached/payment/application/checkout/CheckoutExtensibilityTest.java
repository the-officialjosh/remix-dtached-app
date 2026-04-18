package com.dtached.payment.application.checkout;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link CheckoutOrchestrator} strategy dispatch and the known gap in
 * {@code paymentTypeFallback}.
 *
 * <h3>What each test proves</h3>
 * <ul>
 *   <li>{@link #strategyRegisteredViaConstructorListIsDispatchedOnStart} — the
 *       registry is keyed by intent class identity; no orchestrator edit is
 *       needed to wire a new strategy for an existing intent variant.</li>
 *   <li>{@link #settleDispatchesViaPaymentTypeFallback} — a payment whose
 *       {@code paymentType} (e.g. {@code "PLAYER_CARD_SELF"}) is in the hardcoded
 *       {@code paymentTypeFallback} map correctly routes to the registered
 *       strategy's {@code settle()}.</li>
 *   <li>{@link #settleSkipsStrategyForUnknownPaymentType_gap} — <strong>known
 *       gap</strong>: a payment whose {@code paymentType} is absent from
 *       {@code paymentTypeFallback} silently skips {@code settle()} with a WARN
 *       log. This is NOT compile-forced: adding a 6th checkout type and omitting
 *       it from the fallback map causes silent data loss without a failing test.
 *       This test pins that behaviour so the gap is visible during code review.</li>
 * </ul>
 *
 * <h3>Sealed-interface constraint</h3>
 * <p>{@code CheckoutIntent} is sealed with 5 permitted variants. A genuine new
 * variant can only be added by editing {@code CheckoutIntent.java} — the
 * orchestrator registry itself is open (strategy list injection), but the
 * {@code paymentTypeFallback} map in {@link CheckoutOrchestrator} is a separate,
 * manually-maintained lookup that must also be updated. This test class
 * documents both facts.</p>
 */
class CheckoutExtensibilityTest {

    /**
     * A minimal stand-in strategy wired against {@link CheckoutIntent.PlayerCardSelf}.
     * Used as a proxy for "any strategy bean": the orchestrator dispatches by
     * intent-class identity, so the choice of variant here is not meaningful to
     * the registry proof.
     */
    private static class StandInStrategy implements CheckoutStrategy<CheckoutIntent.PlayerCardSelf> {
        int resolveCount = 0;
        int settleCount = 0;

        @Override public Class<CheckoutIntent.PlayerCardSelf> intentType() {
            return CheckoutIntent.PlayerCardSelf.class;
        }

        @Override public ResolvedCheckout resolve(CheckoutIntent.PlayerCardSelf intent) {
            resolveCount++;
            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl("https://x/s")
                    .setCancelUrl("https://x/c")
                    .setCustomerEmail(intent.actorEmail())
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                    .setCurrency("cad")
                                    .setUnitAmount(2500L)
                                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                            .setName("Fake").build())
                                    .build())
                            .build())
                    .build();
            Payment draft = Payment.builder()
                    .user(User.builder().id(0L).email("test@test.com").build())
                    .amountCents(2500).currency("CAD")
                    .status("PENDING").paymentType("PLAYER_CARD_SELF").build();
            return new ResolvedCheckout(params, List.of(draft), 2500L, "CAD");
        }

        @Override public void settle(Payment payment, String stripeSessionId, Map<String, String> md) {
            settleCount++;
        }
    }

    /**
     * Stand-in strategy for {@link CheckoutIntent.PlayerCardByCoach}.
     * Tracks settle invocations so tests can verify dispatch without wiring a real bean.
     */
    private static class ByCoachStandInStrategy
            implements CheckoutStrategy<CheckoutIntent.PlayerCardByCoach> {
        int settleCount = 0;

        @Override public Class<CheckoutIntent.PlayerCardByCoach> intentType() {
            return CheckoutIntent.PlayerCardByCoach.class;
        }

        @Override public ResolvedCheckout resolve(CheckoutIntent.PlayerCardByCoach intent) {
            throw new UnsupportedOperationException("resolve not needed for settle tests");
        }

        @Override public void settle(Payment payment, String stripeSessionId, Map<String, String> md) {
            settleCount++;
        }
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private CheckoutOrchestrator orchestratorWith(StandInStrategy strategy) {
        return new CheckoutOrchestrator(
                List.of(strategy),
                mock(StripeSessionGateway.class),
                mock(PaymentDraftWriter.class),
                mock(PaymentRepository.class));
    }

    // ─── tests ───────────────────────────────────────────────────────────────

    /**
     * Proves that a strategy is discovered and invoked on {@code start()} purely
     * through constructor-list injection — no orchestrator edit required when a
     * new strategy bean is added to the application context.
     */
    @Test
    void strategyRegisteredViaConstructorListIsDispatchedOnStart() throws Exception {
        StandInStrategy newStrategy = new StandInStrategy();

        StripeSessionGateway stripe = mock(StripeSessionGateway.class);
        PaymentDraftWriter writer = mock(PaymentDraftWriter.class);
        PaymentRepository paymentRepo = mock(PaymentRepository.class);

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(newStrategy), stripe, writer, paymentRepo);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_new");
        when(session.getUrl()).thenReturn("https://stripe.com/pay/new");
        when(stripe.create(any())).thenReturn(session);

        Payment saved = Payment.builder()
                .id(99L).user(User.builder().id(0L).email("test@test.com").build())
                .amountCents(2500).currency("CAD")
                .status("PENDING").paymentType("PLAYER_CARD_SELF").build();
        when(writer.persist(any(), any())).thenReturn(List.of(saved));

        CheckoutSession result = orchestrator.start(
                new CheckoutIntent.PlayerCardSelf("caller@test.com"));

        assertThat(result.stripeSessionId()).isEqualTo("cs_new");
        assertThat(newStrategy.resolveCount).isEqualTo(1);
    }

    /**
     * Proves that {@code settle()} routes to a strategy's {@code settle()} method
     * when the payment's {@code paymentType} is present in the hardcoded
     * {@code paymentTypeFallback} map ({@code "PLAYER_CARD_SELF"} → {@code PlayerCardSelf}).
     */
    @Test
    void settleDispatchesViaPaymentTypeFallback() {
        StandInStrategy strategy = new StandInStrategy();
        PaymentRepository paymentRepo = mock(PaymentRepository.class);

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(strategy),
                mock(StripeSessionGateway.class),
                mock(PaymentDraftWriter.class),
                paymentRepo);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_settle");
        when(session.getPaymentIntent()).thenReturn("pi_settle");
        when(session.getMetadata()).thenReturn(Map.of());

        Payment p = Payment.builder()
                .id(1L).status("PENDING").paymentType("PLAYER_CARD_SELF")
                .user(User.builder().id(0L).email("test@test.com").build())
                .amountCents(2500).currency("CAD")
                .stripeSessionId("cs_settle").build();
        when(paymentRepo.findAllByStripeSessionId("cs_settle")).thenReturn(List.of(p));
        when(paymentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Payment> settled = orchestrator.settle(session);

        assertThat(settled).hasSize(1);
        assertThat(p.getStatus()).isEqualTo("COMPLETED");
        assertThat(strategy.settleCount).isEqualTo(1);
    }

    /**
     * <strong>Gap test — documents a known design weakness.</strong>
     *
     * <p>When a payment row has a {@code paymentType} that is NOT in the
     * hardcoded {@code paymentTypeFallback} map inside {@link CheckoutOrchestrator},
     * {@code dispatchSettle()} silently returns after logging a WARN — it never
     * calls {@code strategy.settle()}. This is <em>not compile-forced</em>: adding
     * a new checkout type (e.g. a hypothetical {@code "MERCH"} type) and omitting
     * it from {@code paymentTypeFallback} causes silent post-payment side-effect
     * loss without a failing test.</p>
     *
     * <p>This test pins the silent-skip behaviour so the gap is visible at review
     * time. It must be updated alongside any fix (e.g. replacing the map with an
     * exhaustive switch or adding an assertion in the orchestrator).</p>
     */
    @Test
    void settleSkipsStrategyForUnknownPaymentType_gap() {
        StandInStrategy strategy = new StandInStrategy();
        PaymentRepository paymentRepo = mock(PaymentRepository.class);

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(strategy),
                mock(StripeSessionGateway.class),
                mock(PaymentDraftWriter.class),
                paymentRepo);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_gap");
        when(session.getPaymentIntent()).thenReturn("pi_gap");
        when(session.getMetadata()).thenReturn(Map.of());

        // "MERCH" is intentionally absent from paymentTypeFallback.
        Payment p = Payment.builder()
                .id(7L).status("PENDING").paymentType("MERCH")
                .user(User.builder().id(0L).email("test@test.com").build())
                .amountCents(5000).currency("CAD")
                .stripeSessionId("cs_gap").build();
        when(paymentRepo.findAllByStripeSessionId("cs_gap")).thenReturn(List.of(p));
        when(paymentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Capture WARN logs from CheckoutOrchestrator to assert the silent-skip path.
        Logger orchestratorLogger = (Logger) LoggerFactory.getLogger(CheckoutOrchestrator.class);
        ListAppender<ILoggingEvent> logCapture = new ListAppender<>();
        logCapture.start();
        orchestratorLogger.addAppender(logCapture);

        try {
            List<Payment> settled = orchestrator.settle(session);

            // GAP: payment is flipped to COMPLETED (the row-level work runs) but
            // strategy.settle() is silently skipped — post-payment side effects are lost.
            assertThat(settled).hasSize(1)
                    .as("row is still returned as settled even though settle() was skipped");
            assertThat(p.getStatus()).isEqualTo("COMPLETED")
                    .as("payment row is completed regardless of the dispatch gap");
            assertThat(strategy.settleCount).isZero()
                    .as("GAP: strategy.settle() was never invoked for unknown paymentType");

            // The only observable signal is a WARN log — this is the gap-indicator.
            assertThat(logCapture.list)
                    .anySatisfy(event -> {
                        assertThat(event.getLevel()).isEqualTo(Level.WARN);
                        assertThat(event.getFormattedMessage())
                                .contains("No settle strategy for paymentType=MERCH");
                    })
                    .as("GAP documented: dispatchSettle logs WARN instead of throwing");
        } finally {
            orchestratorLogger.detachAppender(logCapture);
        }
    }

    // ─── #377 regression: distinct paymentType dispatch ──────────────────────

    /**
     * Regression test for #377: a webhook event for a coach-paid card
     * ({@code paymentType="PLAYER_CARD_BY_COACH"}) must dispatch to
     * {@link CheckoutIntent.PlayerCardByCoach}'s strategy, not the Self strategy.
     *
     * <p>Before the fix, both strategies stamped {@code "PLAYER_CARD"} and the
     * orchestrator's fallback map only mapped that to PlayerCardSelf — so
     * ByCoach settle() was dead code.</p>
     */
    @Test
    void settleDispatchesPlayerCardByCoachToByCoachStrategy() {
        StandInStrategy selfStrategy = new StandInStrategy();
        ByCoachStandInStrategy byCoachStrategy = new ByCoachStandInStrategy();
        PaymentRepository paymentRepo = mock(PaymentRepository.class);

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(selfStrategy, byCoachStrategy),
                mock(StripeSessionGateway.class),
                mock(PaymentDraftWriter.class),
                paymentRepo);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_by_coach");
        when(session.getPaymentIntent()).thenReturn("pi_by_coach");
        when(session.getMetadata()).thenReturn(Map.of());

        Payment p = Payment.builder()
                .id(2L).status("PENDING").paymentType("PLAYER_CARD_BY_COACH")
                .user(User.builder().id(7L).email("coach@test.com").build())
                .player(Player.builder().id(42L).firstName("P").lastName("42").build())
                .amountCents(2500).currency("CAD")
                .stripeSessionId("cs_by_coach").build();
        when(paymentRepo.findAllByStripeSessionId("cs_by_coach")).thenReturn(List.of(p));
        when(paymentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        orchestrator.settle(session);

        assertThat(byCoachStrategy.settleCount).isEqualTo(1)
                .as("PLAYER_CARD_BY_COACH must route to ByCoach strategy");
        assertThat(selfStrategy.settleCount).isZero()
                .as("Self strategy must NOT be invoked for a coach-paid card");
    }

    /**
     * Regression test for #377: a self-paid card ({@code paymentType="PLAYER_CARD_SELF"})
     * must still dispatch to {@link CheckoutIntent.PlayerCardSelf}'s strategy.
     */
    @Test
    void settleDispatchesPlayerCardSelfToSelfStrategy() {
        StandInStrategy selfStrategy = new StandInStrategy();
        ByCoachStandInStrategy byCoachStrategy = new ByCoachStandInStrategy();
        PaymentRepository paymentRepo = mock(PaymentRepository.class);

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(selfStrategy, byCoachStrategy),
                mock(StripeSessionGateway.class),
                mock(PaymentDraftWriter.class),
                paymentRepo);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_self");
        when(session.getPaymentIntent()).thenReturn("pi_self");
        when(session.getMetadata()).thenReturn(Map.of());

        Payment p = Payment.builder()
                .id(3L).status("PENDING").paymentType("PLAYER_CARD_SELF")
                .user(User.builder().id(1L).email("self@test.com").build())
                .player(Player.builder().id(10L).firstName("P").lastName("10").build())
                .amountCents(2500).currency("CAD")
                .stripeSessionId("cs_self").build();
        when(paymentRepo.findAllByStripeSessionId("cs_self")).thenReturn(List.of(p));
        when(paymentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        orchestrator.settle(session);

        assertThat(selfStrategy.settleCount).isEqualTo(1)
                .as("PLAYER_CARD_SELF must route to Self strategy");
        assertThat(byCoachStrategy.settleCount).isZero()
                .as("ByCoach strategy must NOT be invoked for a self-paid card");
    }
}
