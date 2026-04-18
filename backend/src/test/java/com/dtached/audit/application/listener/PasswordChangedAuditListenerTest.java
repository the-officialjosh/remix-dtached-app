package com.dtached.audit.application.listener;

import com.dtached.auth.domain.event.PasswordChangeSource;
import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.audit.application.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordChangedAuditListenerTest {

    @Mock private AuditService auditService;

    @InjectMocks private PasswordChangedAuditListener listener;

    @Test
    void on_shouldWriteAuditRowWithSource() {
        PasswordChanged event = PasswordChanged.of(7L, "user@test.com", "Bob", PasswordChangeSource.SELF_RESET);

        listener.on(event);

        verify(auditService).logAction(eq("USERS"), eq(7L), eq("PASSWORD_CHANGED"),
                eq(7L), isNull(), contains("SELF_RESET"));
    }

    @Test
    void on_shouldWriteAuditRowForForceReset() {
        PasswordChanged event = PasswordChanged.of(7L, "user@test.com", "Bob", PasswordChangeSource.FORCE_RESET);

        listener.on(event);

        verify(auditService).logAction(eq("USERS"), eq(7L), eq("PASSWORD_CHANGED"),
                eq(7L), isNull(), contains("FORCE_RESET"));
    }

    @Test
    void on_shouldWriteAuditRowForChangePassword() {
        PasswordChanged event = PasswordChanged.of(7L, "user@test.com", "Bob", PasswordChangeSource.CHANGE_PASSWORD);

        listener.on(event);

        verify(auditService).logAction(eq("USERS"), eq(7L), eq("PASSWORD_CHANGED"),
                eq(7L), isNull(), contains("CHANGE_PASSWORD"));
    }
}
