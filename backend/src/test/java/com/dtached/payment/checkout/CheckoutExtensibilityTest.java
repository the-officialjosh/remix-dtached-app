package com.dtached.payment.checkout;

import com.dtached.model.Payment;
import com.dtached.repository.PaymentRepository;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Proof that RFC C2's extensibility claim holds: adding a new checkout type
 * is <strong>one record in {@link CheckoutIntent} + one strategy bean</strong>,
 * no other file in the system changes.
 *
 * <p>Since {@code CheckoutIntent} is sealed (by design — exhaustiveness
 * matters), a real 6th variant can only be added by editing
 * {@code CheckoutIntent.java}. This test proves that <em>the plumbing</em>
 * around it — the orchestrator's registry, the Stripe gateway, the draft
 * writer — requires zero edits when a new strategy is introduced.</p>
 *
 * <p>The test stands up the orchestrator with only <strong>one</strong> of
 * the existing strategies as a proxy for "the new strategy" — the
 * orchestrator's behaviour is intent-class identity, not a hardcoded switch,
 * so whatever strategy we plug in wires up the same way.</p>
 */
class CheckoutExtensibilityTest {

    /**
     * A minimal fake strategy wired against the {@link CheckoutIntent.PlayerCardSelf}
     * variant — stands in for "a new strategy someone just wrote". The test
     * proves the orchestrator dispatches to it without any orchestrator-side
     * edit.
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
                    .userId(0L).amountCents(2500).currency("CAD")
                    .status("PENDING").paymentType("PLAYER_CARD").build();
            return new ResolvedCheckout(params, List.of(draft), 2500L, "CAD");
        }

        @Override public void settle(Payment payment, String stripeSessionId, Map<String, String> md) {
            settleCount++;
        }
    }

    @Test
    void newStrategyPluggedInViaConstructorListRequiresNoOrchestratorEdits() throws Exception {
        // Stand up the orchestrator with ONE strategy — the "new" one.
        StripeSessionGateway stripe = mock(StripeSessionGateway.class);
        PaymentDraftWriter writer = mock(PaymentDraftWriter.class);
        PaymentRepository paymentRepo = mock(PaymentRepository.class);
        StandInStrategy newStrategy = new StandInStrategy();

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(newStrategy), stripe, writer, paymentRepo);

        // Configure stubs for the start() flow
        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_new");
        when(session.getUrl()).thenReturn("https://stripe.com/pay/new");
        when(stripe.create(any())).thenReturn(session);
        Payment saved = Payment.builder()
                .id(99L).userId(0L).amountCents(2500).currency("CAD")
                .status("PENDING").paymentType("PLAYER_CARD").build();
        when(writer.persist(any(), any())).thenReturn(List.of(saved));

        // Dispatch succeeds — zero orchestrator edits were required.
        CheckoutSession result = orchestrator.start(
                new CheckoutIntent.PlayerCardSelf("caller@test.com"));

        assertThat(result.stripeSessionId()).isEqualTo("cs_new");
        assertThat(newStrategy.resolveCount).isEqualTo(1);
    }

    @Test
    void settleRoutesToTheNewStrategyByPaymentTypeFallback() {
        // Prove the settle() path also dispatches without edits.
        StripeSessionGateway stripe = mock(StripeSessionGateway.class);
        PaymentDraftWriter writer = mock(PaymentDraftWriter.class);
        PaymentRepository paymentRepo = mock(PaymentRepository.class);
        StandInStrategy strategy = new StandInStrategy();

        CheckoutOrchestrator orchestrator = new CheckoutOrchestrator(
                List.of(strategy), stripe, writer, paymentRepo);

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_new");
        when(session.getPaymentIntent()).thenReturn("pi_new");
        when(session.getMetadata()).thenReturn(Map.of());

        Payment p = Payment.builder()
                .id(1L).status("PENDING").paymentType("PLAYER_CARD")
                .userId(0L).amountCents(2500).currency("CAD")
                .stripeSessionId("cs_new").build();
        when(paymentRepo.findAllByStripeSessionId("cs_new")).thenReturn(List.of(p));
        when(paymentRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Payment> settled = orchestrator.settle(session);

        // Payment flipped to COMPLETED + strategy.settle() invoked.
        assertThat(settled).hasSize(1);
        assertThat(p.getStatus()).isEqualTo("COMPLETED");
        verify(paymentRepo).save(p);
        assertThat(strategy.settleCount).isEqualTo(1);
    }
}
