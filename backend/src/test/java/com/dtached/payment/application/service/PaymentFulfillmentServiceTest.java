package com.dtached.payment.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.payment.application.service.PaymentFulfillmentService;
import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.stripe.model.Charge;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Post-#343: handleCheckoutComplete delegates to {@link CheckoutOrchestrator#settle}
 * and then publishes the B1 fanout events. Its settled-payment loop is the
 * behaviour under test here.
 */
@ExtendWith(MockitoExtension.class)
class PaymentFulfillmentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private CheckoutOrchestrator orchestrator;
    @Mock private RegistrationFulfillmentGateway fulfillmentGateway;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher events;
    @Mock private UniformRequestRepository uniformRequestRepository;
    @Mock private StripeWebhookEventAuditWriter webhookAudit;
    @InjectMocks private PaymentFulfillmentService service;

    private static User user(long id) {
        return User.builder().id(id).email("u" + id + "@test.com").build();
    }

    private static Player player(long id) {
        return Player.builder().id(id).firstName("P").lastName(String.valueOf(id)).build();
    }

    private static void invokeHandleCheckoutComplete(PaymentFulfillmentService service, Session session) {
        try {
            Method m = PaymentFulfillmentService.class
                    .getDeclaredMethod("handleCheckoutComplete", Session.class);
            m.setAccessible(true);
            m.invoke(service, session);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Failed to invoke handleCheckoutComplete", e);
        }
    }

    private Session mockSession(String sessionId) {
        Session session = org.mockito.Mockito.mock(Session.class, org.mockito.Mockito.withSettings().lenient());
        when(session.getId()).thenReturn(sessionId);
        return session;
    }

    @Test
    void playerCardFulfilmentPublishesPaymentFulfilledAndCheckoutCompleted() {
        Payment payment = Payment.builder()
                .id(100L).user(user(7L)).player(player(42L))
                .stripeSessionId("cs_test_abc")
                .amountCents(2500).currency("CAD")
                .status("COMPLETED").paymentType("PLAYER_CARD_SELF").build();
        Session session = mockSession("cs_test_abc");

        when(orchestrator.settle(session)).thenReturn(List.of(payment));

        invokeHandleCheckoutComplete(service, session);

        // Orchestrator.settle owns the registration writes + status flip;
        // this service publishes B1 events for settled rows.
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        List<Object> published = captor.getAllValues();

        PaymentFulfilled pf = (PaymentFulfilled) published.stream()
                .filter(e -> e instanceof PaymentFulfilled).findFirst().orElseThrow();
        assertThat(pf.paymentId()).isEqualTo(100L);
        assertThat(pf.paymentType()).isEqualTo("PLAYER_CARD_SELF");
        assertThat(pf.amountCents()).isEqualTo(2500);
        assertThat(pf.targetId()).isEqualTo(42L);
        assertThat(pf.userId()).isEqualTo(7L);

        CheckoutCompleted cc = (CheckoutCompleted) published.stream()
                .filter(e -> e instanceof CheckoutCompleted).findFirst().orElseThrow();
        assertThat(cc.paymentId()).isEqualTo(100L);
        assertThat(cc.stripeSessionId()).isEqualTo("cs_test_abc");
        assertThat(cc.purpose()).isEqualTo("PLAYER_CARD_SELF");
        assertThat(cc.currency()).isEqualTo("CAD");
    }

    @Test
    void teamEntryFulfilmentRoutesThroughOrchestratorAndPublishesEvents() {
        Payment payment = Payment.builder()
                .id(101L).user(user(7L)).eventRegistrationId(555L)
                .stripeSessionId("cs_test_team")
                .amountCents(10000).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY").description("3 slot").build();
        Session session = mockSession("cs_test_team");

        when(orchestrator.settle(session)).thenReturn(List.of(payment));

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        PaymentFulfilled pf = (PaymentFulfilled) captor.getAllValues().stream()
                .filter(e -> e instanceof PaymentFulfilled).findFirst().orElseThrow();
        assertThat(pf.paymentType()).isEqualTo("TEAM_ENTRY");
        assertThat(pf.targetId()).isEqualTo(555L);
    }

    @Test
    void emptySettledListProducesNoEvents() {
        Session session = mockSession("cs_dup");
        when(orchestrator.settle(session)).thenReturn(List.of());

        invokeHandleCheckoutComplete(service, session);

        // Orchestrator reported nothing to settle (idempotent skip or missing
        // session). No events, no registration writes.
        verify(events, never()).publishEvent(any());
        verify(fulfillmentGateway, never()).apply(any());
    }

    private static void invokeHandleChargeRefunded(PaymentFulfillmentService service, Charge charge) {
        try {
            Method m = PaymentFulfillmentService.class
                    .getDeclaredMethod("handleChargeRefunded", Charge.class);
            m.setAccessible(true);
            m.invoke(service, charge);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Failed to invoke handleChargeRefunded", e);
        }
    }

    private Charge mockFullyRefundedCharge(String paymentIntentId) {
        Charge charge = mock(Charge.class);
        when(charge.getPaymentIntent()).thenReturn(paymentIntentId);
        when(charge.getRefunded()).thenReturn(Boolean.TRUE);
        return charge;
    }

    private Charge mockPartiallyRefundedCharge(String paymentIntentId) {
        Charge charge = mock(Charge.class);
        when(charge.getPaymentIntent()).thenReturn(paymentIntentId);
        when(charge.getRefunded()).thenReturn(Boolean.FALSE);
        return charge;
    }

    @Test
    void handleChargeRefunded_propagatesRefundedIntent_forTeamEntryPayment() {
        Payment payment = Payment.builder()
                .id(200L).user(user(9L)).eventRegistrationId(777L)
                .stripePaymentIntentId("pi_team_entry")
                .amountCents(10000).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY").build();

        when(paymentRepository.findByStripePaymentIntentId("pi_team_entry"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any())).thenReturn(payment);

        Charge charge = mockFullyRefundedCharge("pi_team_entry");
        invokeHandleChargeRefunded(service, charge);

        ArgumentCaptor<RegistrationFulfillment> intentCaptor =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway).apply(intentCaptor.capture());

        RegistrationFulfillment captured = intentCaptor.getValue();
        assertThat(captured).isInstanceOf(RegistrationFulfillment.Refunded.class);
        assertThat(captured.registrationId()).isEqualTo(777L);
        assertThat(payment.getStatus()).isEqualTo("REFUNDED");
    }

    @Test
    void handleChargeRefunded_doesNotPropagate_forPlayerCardPayment() {
        Payment payment = Payment.builder()
                .id(201L).user(user(9L)).player(player(88L))
                .stripePaymentIntentId("pi_player_card")
                .amountCents(2500).currency("CAD")
                .status("COMPLETED").paymentType("PLAYER_CARD").build();

        when(paymentRepository.findByStripePaymentIntentId("pi_player_card"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any())).thenReturn(payment);

        Charge charge = mockFullyRefundedCharge("pi_player_card");
        invokeHandleChargeRefunded(service, charge);

        // PLAYER_CARD has no eventRegistrationId and is not a registration
        // payment type — fulfillmentGateway must never be called.
        verify(fulfillmentGateway, never()).apply(any());
        assertThat(payment.getStatus()).isEqualTo("REFUNDED");
    }

    // ─── I.10 refund webhook idempotency / state edge cases ──────────────
    //
    // Stripe may replay the same charge.refunded event (retry on 5xx,
    // duplicate dispatch). The handler must be safe for repeated delivery
    // and must never downgrade a fully-REFUNDED row to PARTIALLY_REFUNDED
    // when a later partial-refund event arrives out of order.

    @Test
    void handleChargeRefunded_isIdempotent_whenPaymentAlreadyRefunded() {
        java.time.LocalDateTime originalRefundedAt = java.time.LocalDateTime.now().minusHours(1);
        Payment payment = Payment.builder()
                .id(400L).user(user(9L)).eventRegistrationId(500L)
                .stripePaymentIntentId("pi_replay")
                .amountCents(10000).currency("CAD")
                .status("REFUNDED").refundedAt(originalRefundedAt)
                .refundReason("original reason")
                .paymentType("TEAM_ENTRY").build();

        when(paymentRepository.findByStripePaymentIntentId("pi_replay"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any())).thenReturn(payment);

        Charge charge = mockFullyRefundedCharge("pi_replay");
        invokeHandleChargeRefunded(service, charge);

        // Already REFUNDED — payment.refund() must NOT be called again
        // (would throw IllegalStateException). refundedAt and refundReason
        // are preserved from the first refund.
        assertThat(payment.getStatus()).isEqualTo("REFUNDED");
        assertThat(payment.getRefundedAt()).isEqualTo(originalRefundedAt);
        assertThat(payment.getRefundReason()).isEqualTo("original reason");
    }

    @Test
    void handleChargeRefunded_partial_setsPartiallyRefundedStatus() {
        Payment payment = Payment.builder()
                .id(401L).user(user(9L))
                .stripePaymentIntentId("pi_partial")
                .amountCents(10000).currency("CAD")
                .status("COMPLETED").paymentType("PLAYER_CARD_SELF").build();

        when(paymentRepository.findByStripePaymentIntentId("pi_partial"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any())).thenReturn(payment);

        Charge charge = mockPartiallyRefundedCharge("pi_partial");
        invokeHandleChargeRefunded(service, charge);

        assertThat(payment.getStatus()).isEqualTo("PARTIALLY_REFUNDED");
        // Partial refunds do not propagate registration fulfillment —
        // only full refunds trigger the Refunded intent.
        verify(fulfillmentGateway, never()).apply(any());
    }

    @Test
    void handleChargeRefunded_partial_doesNotDowngradeFullyRefundedRow() {
        // Out-of-order webhook delivery: a partial-refund event arrives
        // after the row was already fully refunded. It must not overwrite
        // REFUNDED with PARTIALLY_REFUNDED.
        Payment payment = Payment.builder()
                .id(402L).user(user(9L))
                .stripePaymentIntentId("pi_outoforder")
                .amountCents(10000).currency("CAD")
                .status("REFUNDED").paymentType("PLAYER_CARD_SELF").build();

        when(paymentRepository.findByStripePaymentIntentId("pi_outoforder"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any())).thenReturn(payment);

        Charge charge = mockPartiallyRefundedCharge("pi_outoforder");
        invokeHandleChargeRefunded(service, charge);

        assertThat(payment.getStatus()).isEqualTo("REFUNDED");
    }

    @Test
    void handleChargeRefunded_nullPaymentIntentId_isNoop() {
        Charge charge = mock(Charge.class);
        when(charge.getPaymentIntent()).thenReturn(null);

        invokeHandleChargeRefunded(service, charge);

        verify(paymentRepository, never()).findByStripePaymentIntentId(any());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void handleChargeRefunded_unknownPaymentIntent_isNoop() {
        when(paymentRepository.findByStripePaymentIntentId("pi_missing"))
                .thenReturn(Optional.empty());

        Charge charge = mock(Charge.class);
        when(charge.getPaymentIntent()).thenReturn("pi_missing");
        invokeHandleChargeRefunded(service, charge);

        verify(paymentRepository, never()).save(any());
        verify(fulfillmentGateway, never()).apply(any());
    }

    @Test
    void bulkSessionPublishesOneCheckoutCompletedWithFirstRowAsPrimary() {
        Payment card = Payment.builder()
                .id(10L).user(user(7L)).player(player(42L))
                .stripeSessionId("cs_bulk")
                .amountCents(2500).currency("CAD")
                .status("COMPLETED").paymentType("PLAYER_CARD").build();
        Payment entry = Payment.builder()
                .id(11L).user(user(7L)).eventRegistrationId(100L)
                .stripeSessionId("cs_bulk")
                .amountCents(10000).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY").build();
        Session session = mockSession("cs_bulk");

        when(orchestrator.settle(session)).thenReturn(List.of(card, entry));

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        // 2 PaymentFulfilled (one per row) + 1 CheckoutCompleted
        verify(events, org.mockito.Mockito.times(3)).publishEvent(captor.capture());

        long pfCount = captor.getAllValues().stream().filter(e -> e instanceof PaymentFulfilled).count();
        assertThat(pfCount).isEqualTo(2);

        CheckoutCompleted cc = (CheckoutCompleted) captor.getAllValues().stream()
                .filter(e -> e instanceof CheckoutCompleted).findFirst().orElseThrow();
        // Primary = first row
        assertThat(cc.paymentId()).isEqualTo(10L);
    }

    @Test
    void bulkSessionAggregatesTotalAmountAcrossAllSettledPayments() {
        // 3 team entries at $30 each — the bug was that CheckoutCompleted only
        // carried the primary row's amount (30.00) instead of the summed total
        // (90.00), so the receipt email / in-app notification misreported the
        // charge. The fix surfaces a dedicated totalAmountCents on the event.
        Payment entry1 = Payment.builder()
                .id(21L).user(user(7L)).eventRegistrationId(100L)
                .stripeSessionId("cs_bulk_three")
                .amountCents(3000).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY").build();
        Payment entry2 = Payment.builder()
                .id(22L).user(user(7L)).eventRegistrationId(101L)
                .stripeSessionId("cs_bulk_three")
                .amountCents(3000).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY").build();
        Payment entry3 = Payment.builder()
                .id(23L).user(user(7L)).eventRegistrationId(102L)
                .stripeSessionId("cs_bulk_three")
                .amountCents(3000).currency("CAD")
                .status("COMPLETED").paymentType("TEAM_ENTRY").build();
        Session session = mockSession("cs_bulk_three");

        when(orchestrator.settle(session)).thenReturn(List.of(entry1, entry2, entry3));

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(4)).publishEvent(captor.capture());

        CheckoutCompleted cc = (CheckoutCompleted) captor.getAllValues().stream()
                .filter(e -> e instanceof CheckoutCompleted).findFirst().orElseThrow();
        // Total across all 3 rows is 9000 cents ($90.00), not 3000.
        assertThat(cc.totalAmountCents()).isEqualTo(9000);
        // Primary-row amount (major units) remains for backwards compatibility.
        assertThat(cc.amount()).isEqualByComparingTo(new java.math.BigDecimal("30.00"));
    }

    @Test
    void uniformRequestFulfilmentResolvesTargetIdViaRepository() {
        Payment payment = Payment.builder()
                .id(300L).user(user(7L))
                .stripeSessionId("cs_uniform")
                .amountCents(65000).currency("CAD")
                .status("COMPLETED").paymentType("UNIFORM_REQUEST").build();
        Session session = mockSession("cs_uniform");

        UniformRequest req = UniformRequest.builder().id(42L).build();
        when(orchestrator.settle(session)).thenReturn(List.of(payment));
        when(uniformRequestRepository.findByPayment_Id(300L)).thenReturn(Optional.of(req));

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());

        PaymentFulfilled pf = (PaymentFulfilled) captor.getAllValues().stream()
                .filter(e -> e instanceof PaymentFulfilled).findFirst().orElseThrow();
        assertThat(pf.paymentType()).isEqualTo("UNIFORM_REQUEST");
        // Target id is the UniformRequest row, resolved via payment back-reference.
        assertThat(pf.targetId()).isEqualTo(42L);
    }

    @Test
    void uniformRequestFulfilmentWithoutBackReferenceLeavesTargetIdNull() {
        Payment payment = Payment.builder()
                .id(301L).user(user(7L))
                .stripeSessionId("cs_uniform_nobackref")
                .amountCents(65000).currency("CAD")
                .status("COMPLETED").paymentType("UNIFORM_REQUEST").build();
        Session session = mockSession("cs_uniform_nobackref");

        when(orchestrator.settle(session)).thenReturn(List.of(payment));
        when(uniformRequestRepository.findByPayment_Id(301L)).thenReturn(Optional.empty());

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        PaymentFulfilled pf = (PaymentFulfilled) captor.getAllValues().stream()
                .filter(e -> e instanceof PaymentFulfilled).findFirst().orElseThrow();
        assertThat(pf.targetId()).isNull();
    }

    @Test
    void singleRowSessionTotalAmountCentsMatchesPrimaryAmount() {
        Payment payment = Payment.builder()
                .id(100L).user(user(7L)).player(player(42L))
                .stripeSessionId("cs_test_solo")
                .amountCents(2500).currency("CAD")
                .status("COMPLETED").paymentType("PLAYER_CARD_SELF").build();
        Session session = mockSession("cs_test_solo");

        when(orchestrator.settle(session)).thenReturn(List.of(payment));

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());

        CheckoutCompleted cc = (CheckoutCompleted) captor.getAllValues().stream()
                .filter(e -> e instanceof CheckoutCompleted).findFirst().orElseThrow();
        // Single row: total equals the only line item's amountCents.
        assertThat(cc.totalAmountCents()).isEqualTo(2500);
    }
}
