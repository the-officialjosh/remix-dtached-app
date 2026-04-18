package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Orchestrator is the integration point for every strategy. Tests dispatch
 * through start() and settle() against an in-test stub registry.
 */
@ExtendWith(MockitoExtension.class)
class CheckoutOrchestratorTest {

    @Mock private StripeSessionGateway stripe;
    @Mock private PaymentDraftWriter draftWriter;
    @Mock private PaymentRepository paymentRepository;

    @Mock private CheckoutStrategy<CheckoutIntent.TeamEntry> teamEntryStrategy;
    @Mock private CheckoutStrategy<CheckoutIntent.PlayerCardSelf> playerCardSelfStrategy;
    @Mock private CheckoutStrategy<CheckoutIntent.PlayerCardByCoach> playerCardByCoachStrategy;

    private CheckoutOrchestrator orchestrator;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void setUp() {
        // lenient: registry construction calls intentType() but downstream
        // tests may never exercise the strategy directly.
        org.mockito.Mockito.lenient().when(teamEntryStrategy.intentType())
                .thenReturn(CheckoutIntent.TeamEntry.class);
        org.mockito.Mockito.lenient().when(playerCardSelfStrategy.intentType())
                .thenReturn(CheckoutIntent.PlayerCardSelf.class);
        org.mockito.Mockito.lenient().when(playerCardByCoachStrategy.intentType())
                .thenReturn(CheckoutIntent.PlayerCardByCoach.class);

        List<CheckoutStrategy<?>> strategies =
                List.of(teamEntryStrategy, playerCardSelfStrategy, playerCardByCoachStrategy);
        orchestrator = new CheckoutOrchestrator(
                strategies, stripe, draftWriter, paymentRepository);
    }

    // ─── start() ─────────────────────────────────────────────

    @Test
    void startDispatchesToStrategyByIntentType() throws Exception {
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();
        User user1 = User.builder().id(1L).email("u1@test.com").build();
        var draft = Payment.builder()
                .amountCents(10000).currency("CAD").paymentType("TEAM_ENTRY")
                .user(user1).status("PENDING").build();
        var resolved = new ResolvedCheckout(params, List.of(draft), 10000L, "CAD");
        var intent = new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L);

        when(teamEntryStrategy.resolve(intent)).thenReturn(resolved);
        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_test_abc");
        when(session.getUrl()).thenReturn("https://stripe.com/pay/abc");
        when(stripe.create(params)).thenReturn(session);
        var saved = Payment.builder()
                .id(42L).amountCents(10000).currency("CAD").paymentType("TEAM_ENTRY")
                .stripeSessionId("cs_test_abc").user(user1).status("PENDING").build();
        when(draftWriter.persist(List.of(draft), "cs_test_abc")).thenReturn(List.of(saved));

        CheckoutSession result = orchestrator.start(intent);

        assertThat(result.stripeSessionId()).isEqualTo("cs_test_abc");
        assertThat(result.redirectUrl()).isEqualTo("https://stripe.com/pay/abc");
        assertThat(result.paymentId()).isEqualTo(42L);
        assertThat(result.amountCents()).isEqualTo(10000L);
        assertThat(result.currency()).isEqualTo("CAD");
    }

    @Test
    void startBulkUsesFirstDraftIdAsPrimary() throws Exception {
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();
        User coach = User.builder().id(7L).email("c7@test.com").build();
        var d1 = Payment.builder().amountCents(2500).currency("CAD")
                .paymentType("PLAYER_CARD_BY_COACH").user(coach).status("PENDING").build();
        var d2 = Payment.builder().amountCents(10000).currency("CAD")
                .paymentType("TEAM_ENTRY").user(coach).status("PENDING").build();

        // Repurpose the TeamEntry mock — it doesn't matter which strategy is
        // used; the orchestrator's draft-handling is strategy-agnostic.
        var intent = new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L);
        when(teamEntryStrategy.resolve(intent))
                .thenReturn(new ResolvedCheckout(params, List.of(d1, d2), 12500L, "CAD"));

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_bulk");
        when(session.getUrl()).thenReturn("https://stripe.com/pay/bulk");
        when(stripe.create(params)).thenReturn(session);

        var s1 = Payment.builder().id(100L).user(coach).status("PENDING")
                .amountCents(2500).currency("CAD").paymentType("PLAYER_CARD_BY_COACH").build();
        var s2 = Payment.builder().id(101L).user(coach).status("PENDING")
                .amountCents(10000).currency("CAD").paymentType("TEAM_ENTRY").build();
        when(draftWriter.persist(List.of(d1, d2), "cs_bulk")).thenReturn(List.of(s1, s2));

        CheckoutSession result = orchestrator.start(intent);

        assertThat(result.paymentId()).isEqualTo(100L);
        assertThat(result.amountCents()).isEqualTo(12500L);
    }

    @Test
    void startThrowsWhenNoStrategyMatches() {
        // A new record type the orchestrator doesn't know about. Use an
        // anonymous class violation — can't be done with sealed interface.
        // Instead, rebuild orchestrator with an EMPTY registry and try to
        // dispatch.
        orchestrator = new CheckoutOrchestrator(
                List.of(), stripe, draftWriter, paymentRepository);

        assertThatThrownBy(() -> orchestrator.start(
                new CheckoutIntent.PlayerCardSelf("p@test.com")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No CheckoutStrategy");
    }

    @Test
    void startPropagatesStripeException() throws Exception {
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();
        User u1 = User.builder().id(1L).email("u1@test.com").build();
        var draft = Payment.builder().amountCents(2500).currency("CAD")
                .paymentType("PLAYER_CARD_SELF").user(u1).status("PENDING").build();

        var intent = new CheckoutIntent.PlayerCardSelf("p@test.com");
        when(playerCardSelfStrategy.resolve(intent))
                .thenReturn(new ResolvedCheckout(params, List.of(draft), 2500L, "CAD"));
        when(stripe.create(params)).thenThrow(mock(StripeException.class));

        assertThatThrownBy(() -> orchestrator.start(intent))
                .isInstanceOf(StripeException.class);
        verify(draftWriter, never()).persist(any(), anyString());
    }

    // ─── settle() ────────────────────────────────────────────

    @Test
    void settleDispatchesPerPayment() {
        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_test_abc");
        when(session.getPaymentIntent()).thenReturn("pi_abc");
        when(session.getMetadata())
                .thenReturn(Map.of("intent_type", "TeamEntry", "payment_type", "TEAM_ENTRY"));

        User coach7 = User.builder().id(7L).email("c7@test.com").build();
        Payment p = Payment.builder()
                .id(1L).status("PENDING").paymentType("TEAM_ENTRY")
                .user(coach7).eventRegistrationId(100L)
                .amountCents(10000).currency("CAD").stripeSessionId("cs_test_abc")
                .build();
        when(paymentRepository.findAllByStripeSessionId("cs_test_abc"))
                .thenReturn(List.of(p));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Payment> processed = orchestrator.settle(session);

        assertThat(processed).hasSize(1);
        assertThat(p.getStatus()).isEqualTo("COMPLETED");
        assertThat(p.getStripePaymentIntentId()).isEqualTo("pi_abc");
        assertThat(p.getCompletedAt()).isNotNull();
        verify(teamEntryStrategy).settle(p, "cs_test_abc", session.getMetadata());
    }

    @Test
    void settleSkipsAlreadyCompleted() {
        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_dup");
        when(session.getMetadata())
                .thenReturn(Map.of("intent_type", "TeamEntry"));

        User coach7b = User.builder().id(7L).email("c7@test.com").build();
        Payment completed = Payment.builder()
                .id(1L).status("COMPLETED").paymentType("TEAM_ENTRY")
                .user(coach7b).eventRegistrationId(100L)
                .amountCents(10000).currency("CAD")
                .stripeSessionId("cs_dup").stripePaymentIntentId("pi_old")
                .build();
        when(paymentRepository.findAllByStripeSessionId("cs_dup"))
                .thenReturn(List.of(completed));

        List<Payment> processed = orchestrator.settle(session);

        assertThat(processed).isEmpty();
        assertThat(completed.getStatus()).isEqualTo("COMPLETED");
        assertThat(completed.getStripePaymentIntentId()).isEqualTo("pi_old");
        verify(teamEntryStrategy, never()).settle(any(), anyString(), any());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void settleHandlesMissingSession() {
        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_missing");
        when(paymentRepository.findAllByStripeSessionId("cs_missing"))
                .thenReturn(List.of());

        List<Payment> processed = orchestrator.settle(session);

        assertThat(processed).isEmpty();
        verify(teamEntryStrategy, never()).settle(any(), anyString(), any());
    }

    @Test
    void settleDispatchesPerRowForBulkSession() {
        // Bulk settlement: the orchestrator dispatches per-row using each
        // row's payment_type, regardless of the session-level metadata which
        // may say COACH_BULK.
        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_bulk");
        when(session.getPaymentIntent()).thenReturn("pi_bulk");
        when(session.getMetadata())
                .thenReturn(Map.of("intent_type", "BulkCoach", "payment_type", "COACH_BULK"));

        User bulkCoach = User.builder().id(7L).email("bulk@test.com").build();
        Player bulkPlayer = Player.builder().id(42L).firstName("P").lastName("42").build();
        Payment card = Payment.builder()
                .id(10L).status("PENDING").paymentType("PLAYER_CARD_BY_COACH")
                .user(bulkCoach).player(bulkPlayer)
                .amountCents(2500).currency("CAD")
                .stripeSessionId("cs_bulk").build();
        Payment entry = Payment.builder()
                .id(11L).status("PENDING").paymentType("TEAM_ENTRY")
                .user(bulkCoach).eventRegistrationId(100L)
                .amountCents(10000).currency("CAD")
                .stripeSessionId("cs_bulk").build();

        when(paymentRepository.findAllByStripeSessionId("cs_bulk"))
                .thenReturn(List.of(card, entry));
        when(paymentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Payment> processed = orchestrator.settle(session);

        assertThat(processed).hasSize(2);
        assertThat(card.getStatus()).isEqualTo("COMPLETED");
        assertThat(entry.getStatus()).isEqualTo("COMPLETED");
        // Each row dispatched to its own strategy — PLAYER_CARD_BY_COACH → ByCoach, not Self
        verify(playerCardByCoachStrategy).settle(card, "cs_bulk", session.getMetadata());
        verify(teamEntryStrategy).settle(entry, "cs_bulk", session.getMetadata());
    }

    // ─── isConfigured() ────────────────────────────────────

    @Test
    void isConfiguredProxiesToStripeGateway() {
        when(stripe.isConfigured()).thenReturn(true);
        assertThat(orchestrator.isStripeConfigured()).isTrue();
    }
}
