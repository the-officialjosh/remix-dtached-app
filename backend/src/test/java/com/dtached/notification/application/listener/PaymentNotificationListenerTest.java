package com.dtached.notification.application.listener;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.notification.application.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentNotificationListenerTest {

    @Mock private NotificationService notificationService;
    @InjectMocks private PaymentNotificationListener listener;

    @Test
    void checkoutCompletedNotifiesPayingUser() {
        CheckoutCompleted event = CheckoutCompleted.of(
                100L, 7L, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);
        listener.on(event);
        verify(notificationService).send(
                eq(7L),
                eq("PAYMENT_COMPLETED"),
                contains("Payment successful"),
                contains("PLAYER_CARD"),
                isNull());
    }

    @Test
    void checkoutCompletedSkipsWhenUserIdNull() {
        CheckoutCompleted event = CheckoutCompleted.of(
                100L, null, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);
        listener.on(event);
        verify(notificationService, never()).send(any(), any(), any(), any(), any());
    }

    @Test
    void notificationFailureIsSwallowed() {
        CheckoutCompleted event = CheckoutCompleted.of(
                100L, 7L, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);
        doThrow(new RuntimeException("DB blip"))
                .when(notificationService).send(any(), any(), any(), any(), any());
        assertThatCode(() -> listener.on(event)).doesNotThrowAnyException();
    }
}
