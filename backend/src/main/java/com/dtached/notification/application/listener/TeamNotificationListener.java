package com.dtached.notification.application.listener;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.notification.application.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import com.dtached.team.domain.entity.Team;

/**
 * Creates the "You are the Head Coach of {team}" in-app notification after
 * a team is provisioned.
 *
 * <p><b>Phase = AFTER_COMMIT + Async.</b> Although the notification is a
 * DB write, it is a <i>separate</i> invariant from team creation and a
 * failure here should not roll the team back. Running after commit also
 * keeps this listener trivial to extend to push / SMS later without
 * touching the orchestrator.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TeamNotificationListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(TeamProvisioned event) {
        try {
            notificationService.send(
                    event.coachUserId(),
                    "TEAM_PROVISIONED",
                    "You are the Head Coach of " + event.teamName(),
                    "Team Tag: " + event.teamTag() + " | Manage player invite codes in the Divisions tab.",
                    null);
            log.debug("TeamNotificationListener sent for teamId={} coachUserId={} eventId={}",
                    event.teamId(), event.coachUserId(), event.eventId());
        } catch (Exception ex) {
            log.error("Failed to send team provisioning notification for teamId={} eventId={}: {}",
                    event.teamId(), event.eventId(), ex.getMessage(), ex);
        }
    }
}
