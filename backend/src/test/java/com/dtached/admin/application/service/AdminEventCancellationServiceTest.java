package com.dtached.admin.application.service;

import com.dtached.event.api.request.UpdateEventRequest;
import com.dtached.event.application.service.EventService;
import com.dtached.payment.application.service.PaymentService;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.stripe.exception.StripeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminEventCancellationServiceTest {

    @Mock private EventRegistrationRepository eventRegistrationRepository;
    @Mock private PaymentService paymentService;
    @Mock private EventService eventService;

    @InjectMocks private AdminEventCancellationService service;

    private static final Long EVENT_ID = 42L;
    private static final String ADMIN = "admin@dtached.com";

    @BeforeEach
    void setUp() {
        // updateEvent returns a DTO; we ignore it, so a null-ish stub is fine.
    }

    @Test
    void cascadeRefundsEveryCompletedPayment() throws StripeException {
        EventRegistration a = reg(1L, payment(100L, "COMPLETED"));
        EventRegistration b = reg(2L, payment(200L, "COMPLETED"));
        when(eventRegistrationRepository.findByEventId(EVENT_ID)).thenReturn(List.of(a, b));

        var result = service.cancelEventAndRefund(EVENT_ID, ADMIN);

        verify(paymentService).refundPayment(eq(100L), eq(ADMIN), eq(null));
        verify(paymentService).refundPayment(eq(200L), eq(ADMIN), eq(null));
        assertThat(result.totalRegistrations()).isEqualTo(2);
        assertThat(result.refundedCount()).isEqualTo(2);
        assertThat(result.skippedCount()).isZero();
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void skipsRegistrationsWithoutCompletedPayment() throws StripeException {
        EventRegistration noPay = reg(1L, null);
        EventRegistration pending = reg(2L, payment(200L, "PENDING"));
        EventRegistration alreadyRefunded = reg(3L, payment(300L, "REFUNDED"));
        when(eventRegistrationRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(noPay, pending, alreadyRefunded));

        var result = service.cancelEventAndRefund(EVENT_ID, ADMIN);

        verify(paymentService, never()).refundPayment(anyLong(), anyString(), any());
        assertThat(result.refundedCount()).isZero();
        assertThat(result.skippedCount()).isEqualTo(3);
    }

    @Test
    void flipsEventStatusToCancelledViaEventService() throws StripeException {
        when(eventRegistrationRepository.findByEventId(EVENT_ID)).thenReturn(List.of());

        service.cancelEventAndRefund(EVENT_ID, ADMIN);

        ArgumentCaptor<UpdateEventRequest> req = ArgumentCaptor.forClass(UpdateEventRequest.class);
        verify(eventService).updateEvent(eq(EVENT_ID), req.capture());
        assertThat(req.getValue().getStatus()).isEqualTo("CANCELLED");
    }

    @Test
    void collectsErrorsAndContinuesOnSingleRowFailure() throws StripeException {
        EventRegistration a = reg(1L, payment(100L, "COMPLETED"));
        EventRegistration b = reg(2L, payment(200L, "COMPLETED"));
        EventRegistration c = reg(3L, payment(300L, "COMPLETED"));
        when(eventRegistrationRepository.findByEventId(EVENT_ID)).thenReturn(List.of(a, b, c));

        lenient().doThrow(new RuntimeException("Stripe: refund already issued"))
                .when(paymentService).refundPayment(eq(200L), anyString(), any());

        var result = service.cancelEventAndRefund(EVENT_ID, ADMIN);

        verify(paymentService).refundPayment(eq(100L), eq(ADMIN), eq(null));
        verify(paymentService).refundPayment(eq(200L), eq(ADMIN), eq(null));
        verify(paymentService).refundPayment(eq(300L), eq(ADMIN), eq(null));
        assertThat(result.refundedCount()).isEqualTo(2);
        assertThat(result.errors()).hasSize(1);
        assertThat(result.errors().get(0)).contains("200");
        // Event is still cancelled even when a single refund fails
        verify(eventService).updateEvent(eq(EVENT_ID), any(UpdateEventRequest.class));
    }

    @Test
    void handlesEmptyEventGracefully() throws StripeException {
        when(eventRegistrationRepository.findByEventId(EVENT_ID)).thenReturn(List.of());

        var result = service.cancelEventAndRefund(EVENT_ID, ADMIN);

        assertThat(result.totalRegistrations()).isZero();
        verify(paymentService, never()).refundPayment(anyLong(), anyString(), any());
        verify(eventService).updateEvent(eq(EVENT_ID), any(UpdateEventRequest.class));
    }

    // ─── Fixture helpers ─────────────────────────────────────────

    private EventRegistration reg(Long id, Payment payment) {
        EventRegistration r = new EventRegistration();
        r.setId(id);
        r.setPayment(payment);
        return r;
    }

    private Payment payment(Long id, String status) {
        Payment p = new Payment();
        p.setId(id);
        p.setStatus(status);
        return p;
    }
}
