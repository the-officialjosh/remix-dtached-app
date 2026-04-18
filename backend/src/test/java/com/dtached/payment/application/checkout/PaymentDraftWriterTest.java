package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentDraftWriterTest {

    @Mock private PaymentRepository paymentRepository;

    @InjectMocks private PaymentDraftWriter writer;

    @Test
    void persistStampsSessionIdAndSavesEach() {
        User u = User.builder().id(1L).email("u@test.com").build();
        Payment draft1 = Payment.builder()
                .user(u).paymentType("PLAYER_CARD")
                .status("PENDING").amountCents(2500).currency("CAD")
                .build();
        Payment draft2 = Payment.builder()
                .user(u).paymentType("PLAYER_CARD")
                .status("PENDING").amountCents(2500).currency("CAD")
                .build();
        when(paymentRepository.save(draft1)).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(100L);
            return p;
        });
        when(paymentRepository.save(draft2)).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(101L);
            return p;
        });

        List<Payment> saved = writer.persist(List.of(draft1, draft2), "cs_test_ABC");

        assertThat(saved).hasSize(2);
        assertThat(draft1.getStripeSessionId()).isEqualTo("cs_test_ABC");
        assertThat(draft2.getStripeSessionId()).isEqualTo("cs_test_ABC");
        assertThat(saved.get(0).getId()).isEqualTo(100L);
        assertThat(saved.get(1).getId()).isEqualTo(101L);
    }

    @Test
    void persistSingleReturnsSavedRow() {
        User u = User.builder().id(1L).email("u@test.com").build();
        Payment draft = Payment.builder()
                .user(u).paymentType("TEAM_ENTRY")
                .status("PENDING").amountCents(10000).currency("CAD")
                .build();
        when(paymentRepository.save(draft)).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(200L);
            return p;
        });

        Payment saved = writer.persistOne(draft, "cs_single");

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        org.mockito.Mockito.verify(paymentRepository).save(captor.capture());
        assertThat(captor.getValue().getStripeSessionId()).isEqualTo("cs_single");
        assertThat(saved.getId()).isEqualTo(200L);
    }
}
