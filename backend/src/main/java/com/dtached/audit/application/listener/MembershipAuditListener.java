package com.dtached.audit.application.listener;

import com.dtached.team.domain.event.CoachInvited;
import com.dtached.player.domain.event.PlayerCardIssued;
import com.dtached.team.domain.event.PlayerJoinedTeam;
import com.dtached.team.domain.event.TeamMembershipRevoked;
import com.dtached.audit.application.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.dtached.player.domain.entity.Player;

/**
 * In-transaction audit for membership lifecycle events:
 * {@link PlayerJoinedTeam}, {@link CoachInvited},
 * {@link TeamMembershipRevoked}, and {@link PlayerCardIssued}.
 *
 * <p>All four listeners are synchronous and run inside the caller's
 * transaction — a failure here rolls back the membership change, because
 * an audit-less write violates the platform invariant.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MembershipAuditListener {

    private final AuditService auditService;

    @EventListener
    public void on(PlayerJoinedTeam event) {
        auditService.logAction(
                "PLAYERS",
                event.playerId(),
                "JOIN_REQUEST",
                null,
                null,
                "Player " + event.userEmail() + " requested to join " + event.teamName()
                        + " [eventId=" + event.eventId() + "]");
        log.debug("MembershipAuditListener recorded PlayerJoinedTeam playerId={}",
                event.playerId());
    }

    @EventListener
    public void on(CoachInvited event) {
        auditService.logAction(
                "TEAM_STAFF",
                event.teamStaffId(),
                "JOIN_REQUEST",
                event.invitedByUserId(),
                null,
                "Coach " + event.userEmail() + " requested to join " + event.teamName()
                        + " as " + event.role()
                        + " [eventId=" + event.eventId() + "]");
        log.debug("MembershipAuditListener recorded CoachInvited teamStaffId={}",
                event.teamStaffId());
    }

    @EventListener
    public void on(TeamMembershipRevoked event) {
        String action = switch (event.memberType()) {
            case "PLAYER" -> "MEMBERSHIP_REJECTED";
            case "STAFF"  -> "STAFF_REMOVED";
            default       -> "MEMBERSHIP_REVOKED";
        };
        String entityType = "STAFF".equals(event.memberType()) ? "TEAM_STAFF" : "PLAYERS";
        auditService.logAction(
                entityType,
                event.memberId(),
                action,
                event.performedByUserId(),
                null,
                "Membership revoked (reason=" + event.reason() + ")"
                        + (event.performedByUserId() == null
                                ? " [system]"
                                : " by user " + event.performedByUserId())
                        + " [eventId=" + event.eventId() + "]");
        log.debug("MembershipAuditListener recorded TeamMembershipRevoked memberId={}",
                event.memberId());
    }

    @EventListener
    public void on(PlayerCardIssued event) {
        auditService.logAction(
                "PLAYER_CARDS",
                event.playerCardId(),
                "CARD_" + event.status(),
                event.userId(),
                null,
                "Player card " + event.cardNumber() + " transitioned to " + event.status()
                        + " [eventId=" + event.eventId() + "]");
        log.debug("MembershipAuditListener recorded PlayerCardIssued cardId={}",
                event.playerCardId());
    }
}
