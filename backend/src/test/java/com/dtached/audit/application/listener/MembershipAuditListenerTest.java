package com.dtached.audit.application.listener;

import com.dtached.team.domain.event.CoachInvited;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.audit.application.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import com.dtached.player.domain.entity.Player;

@ExtendWith(MockitoExtension.class)
class MembershipAuditListenerTest {

    @Mock private AuditService auditService;
    @InjectMocks private MembershipAuditListener listener;

    @Test
    void playerJoinedTeamAudit() {
        PlayerJoinedTeam event = PlayerJoinedTeam.of(
                100L, 1L, 10L, "Lions", "p@t.com", "Pat Test", List.of(5L));
        listener.on(event);
        verify(auditService).logAction(
                eq("PLAYERS"), eq(100L), eq("JOIN_REQUEST"), isNull(), isNull(),
                contains("Player p@t.com requested to join Lions"));
    }

    @Test
    void coachInvitedAudit() {
        CoachInvited event = CoachInvited.of(
                200L, 2L, "c@t.com", 10L, "Lions", "ASSISTANT_COACH", List.of(), 99L);
        listener.on(event);
        verify(auditService).logAction(
                eq("TEAM_STAFF"), eq(200L), eq("JOIN_REQUEST"), eq(99L), isNull(),
                contains("Coach c@t.com requested to join Lions"));
    }

    @Test
    void revokedPlayerUsesMembershipRejectedAction() {
        TeamMembershipRevoked event = TeamMembershipRevoked.of(
                "PLAYER", 15L, 1L, "p@t.com", 10L, "Lions", "REJECTED", 99L);
        listener.on(event);
        verify(auditService).logAction(
                eq("PLAYERS"), eq(15L), eq("MEMBERSHIP_REJECTED"), eq(99L), isNull(),
                contains("reason=REJECTED"));
    }

    @Test
    void revokedStaffUsesStaffRemovedAction() {
        TeamMembershipRevoked event = TeamMembershipRevoked.of(
                "STAFF", 20L, 2L, "c@t.com", 10L, "Lions", "REMOVED", 99L);
        listener.on(event);
        verify(auditService).logAction(
                eq("TEAM_STAFF"), eq(20L), eq("STAFF_REMOVED"), eq(99L), isNull(),
                contains("reason=REMOVED"));
    }

    @Test
    void playerCardIssuedWritesTransitionAudit() {
        PlayerCardIssued event = PlayerCardIssued.of(
                300L, 100L, 1L, "PC-000100", "ACTIVE");
        listener.on(event);
        verify(auditService).logAction(
                eq("PLAYER_CARDS"), eq(300L), eq("CARD_ACTIVE"), eq(1L), isNull(),
                contains("PC-000100"));
    }
}
