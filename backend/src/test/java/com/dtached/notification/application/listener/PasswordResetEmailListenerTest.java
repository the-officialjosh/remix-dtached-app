package com.dtached.notification.application.listener;

import com.dtached.auth.domain.event.PasswordResetRequested;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetEmailListenerTest {

    @Mock private EmailService emailService;
    @Mock private AuditService auditService;

    @InjectMocks private PasswordResetEmailListener listener;

    @Test
    void on_shouldDelegateToEmailService() {
        PasswordResetRequested event = PasswordResetRequested.of(
                42L, "user@test.com", "Alice", "reset-tok-123");

        listener.on(event);

        verify(emailService).sendPasswordResetEmail("user@test.com", "Alice", "reset-tok-123");
        verifyNoInteractions(auditService);
    }

    @Test
    void recordEmailFailure_shouldWriteAuditRowOnError() throws Exception {
        PasswordResetRequested event = PasswordResetRequested.of(
                42L, "user@test.com", "Alice", "reset-tok-123");
        RuntimeException cause = new RuntimeException("SMTP timeout");

        // Access private fallback method via reflection
        java.lang.reflect.Method fallback = PasswordResetEmailListener.class
                .getDeclaredMethod("recordEmailFailure", PasswordResetRequested.class, Exception.class);
        fallback.setAccessible(true);
        fallback.invoke(listener, event, cause);

        verify(auditService).logAction(eq("USERS"), eq(42L), eq("EMAIL_FAILED"),
                isNull(), isNull(), contains("password-reset"));
    }
}
