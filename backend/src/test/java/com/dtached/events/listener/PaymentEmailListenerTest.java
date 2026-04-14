package com.dtached.events.listener;

import com.dtached.events.CheckoutCompleted;
import com.dtached.model.User;
import com.dtached.repository.UserRepository;
import com.dtached.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentEmailListenerTest {

    @Mock private EmailService emailService;
    @Mock private UserRepository userRepository;
    @InjectMocks private PaymentEmailListener listener;

    @Test
    void checkoutCompletedSendsReceiptToLookupedEmail() {
        User user = User.builder().id(7L).email("buyer@test.com").firstName("Alex").build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));

        CheckoutCompleted event = CheckoutCompleted.of(
                100L, 7L, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);

        listener.on(event);

        verify(emailService).send(
                eq("buyer@test.com"),
                contains("receipt"),
                contains("25.00"));
    }

    @Test
    void checkoutCompletedWithoutUserIdIsSilent() {
        CheckoutCompleted event = CheckoutCompleted.of(
                100L, null, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);
        listener.on(event);
        verify(emailService, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void emailFailureIsSwallowed() {
        User user = User.builder().id(7L).email("buyer@test.com").firstName("Alex").build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        doThrow(new RuntimeException("Postmark down"))
                .when(emailService).send(any(), any(), any());

        CheckoutCompleted event = CheckoutCompleted.of(
                100L, 7L, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);

        assertThatCode(() -> listener.on(event)).doesNotThrowAnyException();
    }
}
