package com.dtached.admin.application.service;

import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.DashboardStatsDTO;
import com.dtached.coach.infrastructure.repository.CoachApplicationRepository;
import com.dtached.event.port.EventQueryPort;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.application.service.TeamService;
import com.dtached.player.application.service.PlayerService;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminDashboardService {

    private final UserService userService;
    private final TeamService teamService;
    private final PlayerService playerService;
    private final EventQueryPort eventQueryPort;
    private final CoachApplicationRepository coachApplicationRepository;
    private final UniformRequestRepository uniformRequestRepository;

    @Transactional(readOnly = true)
    public DashboardStatsDTO getDashboardStats() {
        return DashboardStatsDTO.builder()
                .totalUsers(userService.countAll())
                .totalTeams(teamService.countAll())
                .totalPlayers(playerService.countOnboarded())
                .pendingTeams(teamService.countByStatus("PENDING"))
                .freeAgents(playerService.countByStatus("FREE_AGENT"))
                .activeGames(eventQueryPort.countGamesByStatus("live"))
                .pendingCoachApps(coachApplicationRepository.countPendingCoachApplications("APPLIED"))
                .unverifiedPlayers(playerService.countUnverified())
                .totalEvents(eventQueryPort.countEvents())
                .pendingUniformRequests(
                        uniformRequestRepository.countByStatus(UniformRequestStatus.PENDING))
                .build();
    }

    /**
     * Returns the 10 most recently registered users as an activity feed.
     */
    @Transactional(readOnly = true)
    public List<ActivityFeedItemDTO> getRecentActivity() {
        return userService.findRecentRegistrations().stream()
                .map(u -> ActivityFeedItemDTO.builder()
                        .type("registration")
                        .name(((u.getFirstName() != null ? u.getFirstName() : "") + " "
                                + (u.getLastName() != null ? u.getLastName() : "")).trim())
                        .email(u.getEmail())
                        .role(u.getRole() != null ? u.getRole().name() : "UNSET")
                        .createdAt(u.getCreatedAt())
                        .build())
                .toList();
    }
}
