package com.dtached.team.infrastructure.scheduled;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.notification.application.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import com.dtached.team.domain.entity.Team;

@Component
@RequiredArgsConstructor
@Slf4j
public class PendingMembershipCleanupJob {
    private final PlayerRepository playerRepository;
    private final NotificationService notificationService;

    @Scheduled(cron = "0 0 5 * * *") // 5 AM daily
    public void expireStalePendingMemberships() {
        // Find players with PENDING_APPROVAL status.
        // Players don't have a "pending since" timestamp, so we can't filter by date.
        // For now, just notify — don't auto-reject (too risky without timestamp).
        List<Player> pending = playerRepository.findByMembershipStatus("PENDING_APPROVAL");

        for (Player p : pending) {
            if (p.getUser() != null) {
                notificationService.send(p.getUser().getId(), "REMINDER",
                    "Pending Team Approval",
                    "Your team membership request is still pending. Contact your coach.",
                    "/dashboard");
            }
        }

        if (!pending.isEmpty()) {
            log.info("Found {} players with PENDING_APPROVAL membership status", pending.size());
        }
    }
}
