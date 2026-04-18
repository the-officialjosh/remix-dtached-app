package com.dtached.notification.application.listener;

import com.dtached.payment.domain.event.CheckoutCompleted;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentEmailListenerTest {

    @Mock private EmailService emailService;
    @Mock private UserRepository userRepository;
    @Mock private AuditService auditService;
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
        verifyNoInteractions(auditService);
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
    void recordPaymentEmailFailure_writesAuditRow() throws Exception {
        // Call the fallback method directly (Resilience4j invokes it after retries exhausted)
        CheckoutCompleted event = CheckoutCompleted.of(
                100L, 7L, "cs_test_abc", new BigDecimal("25.00"),
                "CAD", "PLAYER_CARD", 42L);

        var method = PaymentEmailListener.class.getDeclaredMethod(
                "recordPaymentEmailFailure", CheckoutCompleted.class, Exception.class);
        method.setAccessible(true);
        method.invoke(listener, event, new RuntimeException("Postmark down"));

        verify(auditService).logAction(
                eq("PAYMENTS"), eq(100L), eq("EMAIL_FAILED"), isNull(), isNull(),
                contains("Postmark down"));
    }
}
