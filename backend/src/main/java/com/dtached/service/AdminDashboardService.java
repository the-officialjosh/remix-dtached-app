package com.dtached.service;

import com.dtached.dto.ActivityFeedItemDTO;
import com.dtached.dto.DashboardStatsDTO;
import com.dtached.repository.CoachApplicationRepository;
import com.dtached.repository.EventRepository;
import com.dtached.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminDashboardService {

    private final UserService userService;
    private final TeamService teamService;
    private final PlayerService playerService;
    private final GameRepository gameRepository;
    private final CoachApplicationRepository coachApplicationRepository;
    private final EventRepository eventRepository;

    @Transactional(readOnly = true)
    public DashboardStatsDTO getDashboardStats() {
        return DashboardStatsDTO.builder()
                .totalUsers(userService.countAll())
                .totalTeams(teamService.countAll())
                .totalPlayers(playerService.countAll())
                .pendingTeams(teamService.countByStatus("PENDING"))
                .freeAgents(playerService.countByStatus("FREE_AGENT"))
                .activeGames(gameRepository.countByStatus("live"))
                .pendingCoachApps(coachApplicationRepository.countByStatus("APPLIED"))
                .unverifiedPlayers(playerService.countUnverified())
                .totalEvents(eventRepository.count())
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
