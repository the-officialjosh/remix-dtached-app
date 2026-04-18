package com.dtached.notification.application.listener;

import com.dtached.auth.domain.event.PasswordChangeSource;
import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordChangedEmailListenerTest {

    @Mock private EmailService emailService;
    @Mock private AuditService auditService;

    @InjectMocks private PasswordChangedEmailListener listener;

    @Test
    void on_shouldDelegateToEmailService() {
        PasswordChanged event = PasswordChanged.of(5L, "user@test.com", "Carol", PasswordChangeSource.CHANGE_PASSWORD);

        listener.on(event);

        verify(emailService).sendPasswordChangedEmail("user@test.com", "Carol");
        verifyNoInteractions(auditService);
    }

    @Test
    void recordEmailFailure_shouldWriteAuditRowOnError() throws Exception {
        PasswordChanged event = PasswordChanged.of(5L, "user@test.com", "Carol", PasswordChangeSource.CHANGE_PASSWORD);
        RuntimeException cause = new RuntimeException("SMTP down");

        java.lang.reflect.Method fallback = PasswordChangedEmailListener.class
                .getDeclaredMethod("recordEmailFailure", PasswordChanged.class, Exception.class);
        fallback.setAccessible(true);
        fallback.invoke(listener, event, cause);

        verify(auditService).logAction(eq("USERS"), eq(5L), eq("EMAIL_FAILED"),
                isNull(), isNull(), contains("password-changed"));
    }
}
