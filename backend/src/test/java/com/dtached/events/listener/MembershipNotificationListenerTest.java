package com.dtached.events.listener;

import com.dtached.events.CoachInvited;
import com.dtached.events.PlayerCardIssued;
import com.dtached.events.PlayerJoinedTeam;
import com.dtached.events.TeamMembershipRevoked;
import com.dtached.service.AuditService;
import com.dtached.service.NotificationService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MembershipNotificationListenerTest {

    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;
    @InjectMocks private MembershipNotificationListener listener;

    @Test
    void playerJoinedNotifiesUser() {
        listener.on(PlayerJoinedTeam.of(100L, 1L, 10L, "Lions", "p@t.com", List.of()));
        verify(notificationService).send(
                eq(1L),
                eq("PLAYER_JOIN_REQUESTED"),
                contains("Lions"),
                contains("Lions"),
                isNull());
    }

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

    @Test
    void notificationFailure_writesAuditRow() {
        doThrow(new RuntimeException("DB blip"))
                .when(notificationService).send(any(), any(), any(), any(), any());

        listener.on(PlayerJoinedTeam.of(100L, 1L, 10L, "Lions", "p@t.com", List.of()));

        verify(auditService).logAction(
                eq("TEAMS"), eq(10L), eq("NOTIFICATION_FAILED"), isNull(), isNull(),
                contains("DB blip"));
    }
}
