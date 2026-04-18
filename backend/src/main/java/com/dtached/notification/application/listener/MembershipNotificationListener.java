package com.dtached.notification.application.listener;

import com.dtached.team.domain.event.CoachInvited;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * AFTER_COMMIT async notifications for membership lifecycle events.
 *
 * <p>Each listener catches and logs its own exceptions so a notification
 * failure cannot propagate back to the publisher thread or roll back the
 * underlying write. Retries (if any) are the concern of Resilience4j or
 * a durable outbox — not this layer.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MembershipNotificationListener {

    private final NotificationService notificationService;
    private final AuditService auditService;
    private final TeamStaffRepository teamStaffRepository;

    /**
     * Notifies the team's head coach that a new player join request has arrived
     * and requires their approval or rejection. The joining player already knows
     * they submitted the request, so they are not the actionable recipient here.
     *
     * <p>If no head coach is found (legacy / system team row), the notification
     * is silently skipped — consistent with the {@code TeamMembershipRevoked}
     * handler's null-userId guard.
     */
    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PlayerJoinedTeam event) {
        List<TeamStaff> coaches = teamStaffRepository
                .findByTeamIdAndRoleWithUser(event.teamId(), TeamStaffRole.HEAD_COACH);
        if (coaches.isEmpty()) {
            // No head coach on record — legacy / system row. Nothing to notify.
            log.warn("No head coach found for team {} — skipping player-join notification playerId={} eventId={}",
                    event.teamId(), event.playerId(), event.eventId());
            return;
        }
        if (coaches.size() > 1) {
            log.warn("Team {} has {} HEAD_COACH rows — data integrity issue; picking first for notification",
                    event.teamId(), coaches.size());
        }
        Long headCoachUserId = coaches.get(0).getUser().getId();
        try {
            notificationService.send(
                    headCoachUserId,
                    "PLAYER_JOIN_REQUESTED",
                    "New join request for " + event.teamName(),
                    event.playerDisplayName() + " is requesting to join " + event.teamName()
                            + ". Approve or reject from your team dashboard.",
                    null);
        } catch (Exception ex) {
            log.error("Failed to send player-join notification playerId={} eventId={}: {}",
                    event.playerId(), event.eventId(), ex.getMessage(), ex);
            auditService.logAction("TEAMS", event.teamId(), "NOTIFICATION_FAILED", null, null,
                    "Failed to send player-join notification: " + ex.getMessage());
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(CoachInvited event) {
        try {
            notificationService.send(
                    event.userId(),
                    "COACH_JOIN_REQUESTED",
                    "Join request sent for " + event.teamName(),
                    "Your request to join " + event.teamName() + " as " + event.role()
                            + " is pending approval from the head coach.",
                    null);
        } catch (Exception ex) {
            log.error("Failed to send coach-invited notification teamStaffId={} eventId={}: {}",
                    event.teamStaffId(), event.eventId(), ex.getMessage(), ex);
            auditService.logAction("TEAMS", event.teamId(), "NOTIFICATION_FAILED", null, null,
                    "Failed to send coach-invited notification: " + ex.getMessage());
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(TeamMembershipRevoked event) {
        if (event.userId() == null) {
            // No user to notify (legacy / system-removed row).
            return;
        }
        try {
            String title = "STAFF".equals(event.memberType())
                    ? "Removed from " + event.teamName()
                    : "Membership rejected for " + event.teamName();
            notificationService.send(
                    event.userId(),
                    "MEMBERSHIP_REVOKED",
                    title,
                    "Reason: " + event.reason() + ".",
                    null);
        } catch (Exception ex) {
            log.error("Failed to send revoked-membership notification memberId={} eventId={}: {}",
                    event.memberId(), event.eventId(), ex.getMessage(), ex);
            auditService.logAction("TEAMS", event.teamId(), "NOTIFICATION_FAILED", null, null,
                    "Failed to send revoked-membership notification: " + ex.getMessage());
        }
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PlayerCardIssued event) {
        // Only notify on state transitions that matter to the player — creation
        // of the PENDING placeholder is silent.
        if (event.userId() == null || "PENDING".equals(event.status())) {
            return;
        }
        try {
            String title = switch (event.status()) {
                case "ACTIVE" -> "Your player card is active";
                case "PAID"   -> "Player card purchase confirmed";
                default        -> "Player card " + event.status();
            };
            notificationService.send(
                    event.userId(),
                    "PLAYER_CARD_" + event.status(),
                    title,
                    "Card " + event.cardNumber() + " is now " + event.status() + ".",
                    null);
        } catch (Exception ex) {
            log.error("Failed to send player-card notification cardId={} eventId={}: {}",
                    event.playerCardId(), event.eventId(), ex.getMessage(), ex);
            auditService.logAction("TEAMS", event.playerCardId(), "NOTIFICATION_FAILED", null, null,
                    "Failed to send player-card notification: " + ex.getMessage());
        }
    }
}
