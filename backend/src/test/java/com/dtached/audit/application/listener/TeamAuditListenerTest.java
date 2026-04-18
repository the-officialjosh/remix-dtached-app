package com.dtached.audit.application.listener;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.audit.application.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TeamAuditListenerTest {

    @Mock private AuditService auditService;
    @InjectMocks private TeamAuditListener listener;

    @Test
    void onTeamProvisionedWritesAuditRow() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", "Montreal",
                99L, "coach@test.com", "TempPass1", "LION-ELITE-P-1234");

        listener.on(event);

        verify(auditService).logAction(
                eq("TEAMS"),
                eq(42L),
                eq("PROVISION"),
                isNull(),
                isNull(),
                contains("Provisioned team: Lions"));
    }

    @Test
    void descriptionIncludesEventIdForCorrelation() {
        TeamProvisioned event = TeamProvisioned.of(
                42L, "Lions", "DTX-ABCDEF", null,
                99L, "coach@test.com", null, "LION-ELITE-P-1234");

        listener.on(event);

        verify(auditService).logAction(
                eq("TEAMS"), eq(42L), eq("PROVISION"), isNull(), isNull(),
                contains(event.eventId().toString()));
    }
}
