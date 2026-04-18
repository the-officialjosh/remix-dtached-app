package com.dtached.notification.application.listener;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class TeamEmailListenerTest {

    @Mock private EmailService emailService;
    @Mock private AuditService auditService;
    @InjectMocks private TeamEmailListener listener;

    @Test
    void on_sendsEmail_successfully() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        listener.on(event);

        verify(emailService).sendTeamProvisioningEmail(
                "coach@test.com", "Lions", "DTX-ABCDEF", "TempPass1");
        verifyNoInteractions(auditService);
    }

    @Test
    void on_withExistingUser_omitsTempPassword() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", null,
                99L, "coach@test.com", null, "LION-ELITE-P-1234");

        listener.on(event);

        verify(emailService).sendTeamProvisioningEmail(
                "coach@test.com", "Lions", "DTX-ABCDEF", null);
        verifyNoInteractions(auditService);
    }

    @Test
    void recordTeamEmailFailure_writesAuditRow() throws Exception {
        // Call the fallback method directly (Resilience4j invokes it after retries exhausted)
        TeamProvisioned event = TeamProvisioned.of(
                1L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        var method = TeamEmailListener.class.getDeclaredMethod(
                "recordTeamEmailFailure", TeamProvisioned.class, Exception.class);
        method.setAccessible(true);
        method.invoke(listener, event, new RuntimeException("SMTP timeout"));

        verify(auditService).logAction(
                eq("TEAMS"), eq(1L), eq("EMAIL_FAILED"), isNull(), isNull(),
                contains("SMTP timeout"));
    }
}
