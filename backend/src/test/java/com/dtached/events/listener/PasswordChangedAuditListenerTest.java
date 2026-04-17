package com.dtached.events.listener;

import com.dtached.events.PasswordChanged;
import com.dtached.service.AuditService;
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
        PasswordChanged event = PasswordChanged.of(7L, "user@test.com", "Bob", "self-reset");

        listener.on(event);

        verify(auditService).logAction(eq("USERS"), eq(7L), eq("PASSWORD_CHANGED"),
                eq(7L), isNull(), contains("self-reset"));
    }

    @Test
    void on_shouldWriteAuditRowForForceReset() {
        PasswordChanged event = PasswordChanged.of(7L, "user@test.com", "Bob", "force-reset");

        listener.on(event);

        verify(auditService).logAction(eq("USERS"), eq(7L), eq("PASSWORD_CHANGED"),
                eq(7L), isNull(), contains("force-reset"));
    }

    @Test
    void on_shouldWriteAuditRowForChangePassword() {
        PasswordChanged event = PasswordChanged.of(7L, "user@test.com", "Bob", "change-password");

        listener.on(event);

        verify(auditService).logAction(eq("USERS"), eq(7L), eq("PASSWORD_CHANGED"),
                eq(7L), isNull(), contains("change-password"));
    }
}
