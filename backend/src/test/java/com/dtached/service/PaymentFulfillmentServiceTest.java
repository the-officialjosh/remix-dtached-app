package com.dtached.service;

import com.dtached.events.CheckoutCompleted;
import com.dtached.events.PaymentFulfilled;
import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.repository.PaymentRepository;
import com.dtached.repository.PlayerRepository;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Focused unit tests for the Stripe-webhook fulfilment paths. We invoke the
 * private {@code handleCheckoutComplete} via reflection so the tests can exercise
 * event publishing without having to forge a full Stripe
 * {@link com.stripe.model.Event} envelope — the webhook parsing is not the
 * behaviour under test here.
 */
@ExtendWith(MockitoExtension.class)
class PaymentFulfillmentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private RegistrationFulfillmentGateway fulfillmentGateway;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher events;
    @InjectMocks private PaymentFulfillmentService service;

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

    private Session mockSession(String sessionId, String paymentIntent, Map<String, String> metadata) {
        // Lenient because some tests don't fulfil payments and therefore never
        // call getPaymentIntent or getMetadata.
        Session session = org.mockito.Mockito.mock(Session.class, org.mockito.Mockito.withSettings().lenient());
        when(session.getId()).thenReturn(sessionId);
        when(session.getPaymentIntent()).thenReturn(paymentIntent);
        ReflectionTestUtils.setField(session, "metadata", metadata);
        return session;
    }

    @Test
    void playerCardFulfilmentPublishesPaymentFulfilledAndCheckoutCompleted() {
        Payment payment = Payment.builder()
                .id(100L)
                .userId(7L)
                .playerId(42L)
                .stripeSessionId("cs_test_abc")
                .amountCents(2500)
                .currency("CAD")
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .build();
        Player player = Player.builder().id(42L).build();
        Session session = mockSession("cs_test_abc", "pi_test_123", Map.of());

        when(paymentRepository.findAllByStripeSessionId("cs_test_abc")).thenReturn(List.of(payment));
        when(playerRepository.findById(42L)).thenReturn(Optional.of(player));

        invokeHandleCheckoutComplete(service, session);

        assertThat(payment.getStatus()).isEqualTo("COMPLETED");
        assertThat(player.getIsVerified()).isTrue();
        verify(paymentRepository).save(payment);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        List<Object> published = captor.getAllValues();

        PaymentFulfilled pf = (PaymentFulfilled) published.stream()
                .filter(e -> e instanceof PaymentFulfilled).findFirst().orElseThrow();
        assertThat(pf.paymentId()).isEqualTo(100L);
        assertThat(pf.paymentType()).isEqualTo("PLAYER_CARD");
        assertThat(pf.amountCents()).isEqualTo(2500);
        assertThat(pf.targetId()).isEqualTo(42L);
        assertThat(pf.userId()).isEqualTo(7L);

        CheckoutCompleted cc = (CheckoutCompleted) published.stream()
                .filter(e -> e instanceof CheckoutCompleted).findFirst().orElseThrow();
        assertThat(cc.paymentId()).isEqualTo(100L);
        assertThat(cc.stripeSessionId()).isEqualTo("cs_test_abc");
        assertThat(cc.purpose()).isEqualTo("PLAYER_CARD");
        assertThat(cc.currency()).isEqualTo("CAD");
    }

    @Test
    void teamEntryFulfilmentRoutesThroughGatewayAndPublishesEvents() {
        Payment payment = Payment.builder()
                .id(101L)
                .userId(7L)
                .eventRegistrationId(555L)
                .stripeSessionId("cs_test_team")
                .amountCents(10000)
                .currency("CAD")
                .status("PENDING")
                .paymentType("TEAM_ENTRY")
                .description("3 slot")
                .build();
        Session session = mockSession("cs_test_team", "pi_test_team", Map.of());

        when(paymentRepository.findAllByStripeSessionId("cs_test_team")).thenReturn(List.of(payment));

        invokeHandleCheckoutComplete(service, session);

        ArgumentCaptor<RegistrationFulfillment> intentCap = ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway).apply(intentCap.capture());
        assertThat(intentCap.getValue()).isInstanceOf(RegistrationFulfillment.TeamEntryPaid.class);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events, org.mockito.Mockito.times(2)).publishEvent(captor.capture());
        PaymentFulfilled pf = (PaymentFulfilled) captor.getAllValues().stream()
                .filter(e -> e instanceof PaymentFulfilled).findFirst().orElseThrow();
        assertThat(pf.paymentType()).isEqualTo("TEAM_ENTRY");
        assertThat(pf.targetId()).isEqualTo(555L);
    }

    @Test
    void alreadyCompletedPaymentIsSkippedAndNoEventsPublished() {
        Payment completed = Payment.builder()
                .id(102L)
                .status("COMPLETED")
                .stripeSessionId("cs_dup")
                .build();
        Session session = mockSession("cs_dup", "pi_dup", Map.of());

        when(paymentRepository.findAllByStripeSessionId("cs_dup")).thenReturn(List.of(completed));

        invokeHandleCheckoutComplete(service, session);

        // Idempotency: status stays, no writes, no events.
        assertThat(completed.getStatus()).isEqualTo("COMPLETED");
        verify(paymentRepository, never()).save(any(Payment.class));
        verify(events, never()).publishEvent(any());
    }

    @Test
    void emptyPaymentSetProducesNoEvents() {
        Session session = mockSession("cs_missing", "pi_missing", Map.of());
        when(paymentRepository.findAllByStripeSessionId("cs_missing")).thenReturn(List.of());

        invokeHandleCheckoutComplete(service, session);

        verify(events, never()).publishEvent(any());
        verify(paymentRepository, never()).save(any(Payment.class));
    }
}
