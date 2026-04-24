package com.dtached.uniform.application.event;

import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.uniform.application.service.UniformStatusMachine;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformPaidListenerTest {

    @Mock UniformRequestRepository requestRepo;
    @Mock UniformRequestStatusEventRepository eventRepo;
    @Spy UniformStatusMachine statusMachine = new UniformStatusMachine();

    @InjectMocks UniformPaidListener listener;

    UniformRequest req;

    @BeforeEach
    void setUp() {
        req = UniformRequest.builder()
                .id(9L)
                .status(UniformRequestStatus.QUOTED)
                .build();
    }

    private PaymentFulfilled event(String paymentType, Long paymentId) {
        return new PaymentFulfilled(
                UUID.randomUUID(), Instant.now(), 1,
                paymentId, 1L, paymentType, 65000, "CAD", 9L);
    }

    @Test
    void flipsQuotedToPaidForUniformRequestPayment() {
        when(requestRepo.findByPayment_Id(77L)).thenReturn(Optional.of(req));

        listener.onPaid(event("UNIFORM_REQUEST", 77L));

        assertThat(req.getStatus()).isEqualTo(UniformRequestStatus.PAID);
        verify(requestRepo).save(req);

        ArgumentCaptor<UniformRequestStatusEvent> captor =
                ArgumentCaptor.forClass(UniformRequestStatusEvent.class);
        verify(eventRepo).save(captor.capture());
        assertThat(captor.getValue().getFromStatus()).isEqualTo(UniformRequestStatus.QUOTED);
        assertThat(captor.getValue().getToStatus()).isEqualTo(UniformRequestStatus.PAID);
        assertThat(captor.getValue().getNote()).contains("77");
    }

    @Test
    void ignoresNonUniformPaymentType() {
        listener.onPaid(event("PLAYER_CARD_SELF", 77L));

        verifyNoInteractions(requestRepo);
        verifyNoInteractions(eventRepo);
    }

    @Test
    void idempotentWhenAlreadyPaid() {
        req.setStatus(UniformRequestStatus.PAID);
        when(requestRepo.findByPayment_Id(77L)).thenReturn(Optional.of(req));

        listener.onPaid(event("UNIFORM_REQUEST", 77L));

        verify(requestRepo, never()).save(any());
        verifyNoInteractions(eventRepo);
    }

    @Test
    void skipsWhenStatusIsNotQuoted() {
        req.setStatus(UniformRequestStatus.PENDING);
        when(requestRepo.findByPayment_Id(77L)).thenReturn(Optional.of(req));

        listener.onPaid(event("UNIFORM_REQUEST", 77L));

        verify(requestRepo, never()).save(any());
        verifyNoInteractions(eventRepo);
    }

    @Test
    void skipsWhenStatusMachineRejectsTransitionFromCancelled() {
        // CANCELLED -> PAID is illegal in the status machine; a replayed PAID
        // event on a cancelled request must warn-log + return, not throw.
        req.setStatus(UniformRequestStatus.CANCELLED);
        when(requestRepo.findByPayment_Id(77L)).thenReturn(Optional.of(req));

        listener.onPaid(event("UNIFORM_REQUEST", 77L));

        verify(requestRepo, never()).save(any());
        verifyNoInteractions(eventRepo);
    }

    @Test
    void noOpWhenRequestNotFound() {
        when(requestRepo.findByPayment_Id(77L)).thenReturn(Optional.empty());

        listener.onPaid(event("UNIFORM_REQUEST", 77L));

        verify(requestRepo, never()).save(any());
        verifyNoInteractions(eventRepo);
    }

    @Test
    void auditFailureDoesNotRollbackStatusChange() {
        when(requestRepo.findByPayment_Id(77L)).thenReturn(Optional.of(req));
        doThrow(new RuntimeException("audit table down")).when(eventRepo).save(any());

        listener.onPaid(event("UNIFORM_REQUEST", 77L));

        assertThat(req.getStatus()).isEqualTo(UniformRequestStatus.PAID);
        verify(requestRepo).save(req);
    }
}
