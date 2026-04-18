package com.dtached.notification.application.listener;

import com.dtached.team.domain.event.CoachInvited;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import com.dtached.team.domain.entity.Team;

@ExtendWith(MockitoExtension.class)
class MembershipNotificationListenerTest {

    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;
    @Mock private TeamStaffRepository teamStaffRepository;
    @InjectMocks private MembershipNotificationListener listener;

    // ── PlayerJoinedTeam ────────────────────────────────────────────────────

    @Test
    void playerJoinedNotifiesHeadCoach() {
        // Team T=10 has head coach C=99; user U=1 is the joiner.
        User coachUser = new User();
        coachUser.setId(99L);
        TeamStaff headCoach = TeamStaff.builder()
                .user(coachUser)
                .role(TeamStaffRole.HEAD_COACH)
                .build();
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(10L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(headCoach));

        listener.on(PlayerJoinedTeam.of(100L, 1L, 10L, "Lions", "p@t.com", "Pat Test", List.of()));

        // Must notify the coach (99L), NOT the joiner (1L).
        verify(notificationService).send(
                eq(99L),
                eq("PLAYER_JOIN_REQUESTED"),
                contains("Lions"),
                contains("Pat Test"),
                isNull());
        verify(notificationService, never()).send(eq(1L), any(), any(), any(), any());
    }

    @Test
    void playerJoinedSkipsWhenNoHeadCoach() {
        // Team has no head coach yet — legacy / system row. Should be silent.
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(10L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of());

        listener.on(PlayerJoinedTeam.of(100L, 1L, 10L, "Lions", "p@t.com", "Pat Test", List.of()));

        verify(notificationService, never()).send(any(), any(), any(), any(), any());
    }

    @Test
    void playerJoined_notificationFailure_writesAuditRow() {
        User coachUser = new User();
        coachUser.setId(99L);
        TeamStaff headCoach = TeamStaff.builder()
                .user(coachUser)
                .role(TeamStaffRole.HEAD_COACH)
                .build();
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(10L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(headCoach));
        doThrow(new RuntimeException("DB blip"))
                .when(notificationService).send(any(), any(), any(), any(), any());

        listener.on(PlayerJoinedTeam.of(100L, 1L, 10L, "Lions", "p@t.com", "Pat Test", List.of()));

        verify(auditService).logAction(
                eq("TEAMS"), eq(10L), eq("NOTIFICATION_FAILED"), isNull(), isNull(),
                contains("DB blip"));
    }

    @Test
    void playerJoined_multipleHeadCoaches_picksFirstAndDoesNotThrow() {
        // Data-corruption scenario: two HEAD_COACH rows on the same team.
        // Listener must pick the first row, send one notification, and not throw
        // IncorrectResultSizeDataAccessException.
        User coachUser1 = new User();
        coachUser1.setId(99L);
        User coachUser2 = new User();
        coachUser2.setId(88L);
        TeamStaff coach1 = TeamStaff.builder().user(coachUser1).role(TeamStaffRole.HEAD_COACH).build();
        TeamStaff coach2 = TeamStaff.builder().user(coachUser2).role(TeamStaffRole.HEAD_COACH).build();
        when(teamStaffRepository.findByTeamIdAndRoleWithUser(10L, TeamStaffRole.HEAD_COACH))
                .thenReturn(List.of(coach1, coach2));

        listener.on(PlayerJoinedTeam.of(100L, 1L, 10L, "Lions", "p@t.com", "Pat Test", List.of()));

        // Exactly one notification sent to the first coach (99L).
        verify(notificationService, times(1)).send(
                eq(99L), eq("PLAYER_JOIN_REQUESTED"), any(), any(), isNull());
        // Second coach must NOT be notified.
        verify(notificationService, never()).send(eq(88L), any(), any(), any(), any());
    }

    // ── CoachInvited ────────────────────────────────────────────────────────

    @Test
    void coachInvitedNotifiesUser() {
        listener.on(CoachInvited.of(200L, 2L, "c@t.com", 10L, "Lions",
                "ASSISTANT_COACH", List.of(), null));
        verify(notificationService).send(
                eq(2L),
                eq("COACH_JOIN_REQUESTED"),
                contains("Lions"),
                contains("ASSISTANT_COACH"),
                isNull());
    }

    // ── TeamMembershipRevoked ───────────────────────────────────────────────

    @Test
    void revokedSkipsWhenUserIdIsNull() {
        listener.on(TeamMembershipRevoked.of(
                "PLAYER", 15L, null, null, 10L, "Lions", "REJECTED", 99L));
        verify(notificationService, never()).send(any(), any(), any(), any(), any());
    }

    @Test
    void revokedSendsUserNotificationWhenUserKnown() {
        listener.on(TeamMembershipRevoked.of(
                "PLAYER", 15L, 1L, "p@t.com", 10L, "Lions", "REJECTED", 99L));
        verify(notificationService).send(
                eq(1L),
                eq("MEMBERSHIP_REVOKED"),
                contains("Membership rejected"),
                contains("REJECTED"),
                isNull());
    }

    // ── PlayerCardIssued ────────────────────────────────────────────────────

    @Test
    void playerCardPendingIsSilent() {
        listener.on(PlayerCardIssued.of(300L, 100L, 1L, "PC-000100", "PENDING"));
        verify(notificationService, never()).send(any(), any(), any(), any(), any());
    }

    @Test
    void playerCardActiveNotifiesUser() {
        listener.on(PlayerCardIssued.of(300L, 100L, 1L, "PC-000100", "ACTIVE"));
        verify(notificationService).send(
                eq(1L),
                eq("PLAYER_CARD_ACTIVE"),
                contains("active"),
                contains("PC-000100"),
                isNull());
    }

    // ── Legacy failure test replaced by playerJoined_notificationFailure_writesAuditRow ──
}
