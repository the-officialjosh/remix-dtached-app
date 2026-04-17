package com.dtached.service;

import com.dtached.dto.ActivityFeedItemDTO;
import com.dtached.dto.DashboardStatsDTO;
import com.dtached.repository.CoachApplicationRepository;
import com.dtached.repository.EventRepository;
import com.dtached.repository.GameRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.TeamRepository;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final GameRepository gameRepository;
    private final CoachApplicationRepository coachApplicationRepository;
    private final EventRepository eventRepository;

    @Transactional(readOnly = true)
    public DashboardStatsDTO getDashboardStats() {
        return DashboardStatsDTO.builder()
                .totalUsers(userRepository.count())
                .totalTeams(teamRepository.count())
                .totalPlayers(playerRepository.count())
                .pendingTeams(teamRepository.countByStatus("PENDING"))
                .freeAgents(playerRepository.countByStatus("FREE_AGENT"))
                .activeGames(gameRepository.countByStatus("live"))
                .pendingCoachApps(coachApplicationRepository.countByStatus("APPLIED"))
                .unverifiedPlayers(playerRepository.countByIsVerifiedFalse())
                .totalEvents(eventRepository.count())
                .build();
    }

    /**
     * Returns the 10 most recently registered users as an activity feed.
     */
    @Transactional(readOnly = true)
    public List<ActivityFeedItemDTO> getRecentActivity() {
        return userRepository.findTop10ByOrderByCreatedAtDesc().stream()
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
