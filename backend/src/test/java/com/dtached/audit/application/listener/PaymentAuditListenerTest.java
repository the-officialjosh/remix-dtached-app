package com.dtached.audit.application.listener;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.audit.application.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentAuditListenerTest {

    @Mock private AuditService auditService;
    @InjectMocks private PaymentAuditListener listener;

    @Test
    void checkoutCompletedAudit() {
        CheckoutCompleted event = CheckoutCompleted.of(
                100L, 7L, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);
        listener.on(event);
        verify(auditService).logAction(
                eq("PAYMENT"), eq(100L), eq("CHECKOUT_COMPLETED"), eq(7L), isNull(),
                contains("cs_test_abc"));
    }

    @Test
    void paymentFulfilledAuditIncludesTargetId() {
        PaymentFulfilled event = PaymentFulfilled.of(
                100L, 7L, "TEAM_ENTRY", 10000, "CAD", 555L);
        listener.on(event);
        verify(auditService).logAction(
                eq("PAYMENT"), eq(100L), eq("FULFILLED"), eq(7L), isNull(),
                contains("targetId=555"));
    }

    @Test
    void paymentFulfilledAuditHandlesNullTarget() {
        PaymentFulfilled event = PaymentFulfilled.of(
                100L, 7L, "PLAYER_CARD", 2500, "CAD", null);
        listener.on(event);
        verify(auditService).logAction(
                eq("PAYMENT"), eq(100L), eq("FULFILLED"), eq(7L), isNull(),
                contains("Payment fulfilled (PLAYER_CARD)"));
    }
}
