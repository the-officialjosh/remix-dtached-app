package com.dtached.notification.application.listener;

import com.dtached.auth.domain.event.EmailVerified;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerifiedListenerTest {

    @Mock private EmailService emailService;
    @Mock private AuditService auditService;

    @InjectMocks private EmailVerifiedListener listener;

    @Test
    void on_shouldDelegateToEmailService() {
        EmailVerified event = EmailVerified.of(9L, "user@test.com", "Dave");

        listener.on(event);

        verify(emailService).sendWelcomeEmail("user@test.com", "Dave", null);
        verifyNoInteractions(auditService);
    }

    @Test
    void recordEmailFailure_shouldWriteAuditRowOnError() throws Exception {
        EmailVerified event = EmailVerified.of(9L, "user@test.com", "Dave");
        RuntimeException cause = new RuntimeException("Connection refused");

        java.lang.reflect.Method fallback = EmailVerifiedListener.class
                .getDeclaredMethod("recordEmailFailure", EmailVerified.class, Exception.class);
        fallback.setAccessible(true);
        fallback.invoke(listener, event, cause);

        verify(auditService).logAction(eq("USERS"), eq(9L), eq("EMAIL_FAILED"),
                isNull(), isNull(), contains("welcome"));
    }
}
