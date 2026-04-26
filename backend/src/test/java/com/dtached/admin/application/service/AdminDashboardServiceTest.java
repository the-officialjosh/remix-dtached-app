package com.dtached.admin.application.service;

import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.DashboardStatsDTO;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.coach.infrastructure.repository.CoachApplicationRepository;
import com.dtached.event.port.EventQueryPort;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.application.service.TeamService;
import com.dtached.player.application.service.PlayerService;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminDashboardService")
class AdminDashboardServiceTest {

    @Mock private UserService userService;
    @Mock private TeamService teamService;
    @Mock private PlayerService playerService;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private CoachApplicationRepository coachApplicationRepository;
    @Mock private UniformRequestRepository uniformRequestRepository;

    @InjectMocks private AdminDashboardService adminDashboardService;

    // ─── getDashboardStats() ───

    @Nested
    @DisplayName("getDashboardStats()")
    class GetDashboardStats {

        @Test
        @DisplayName("aggregates all counts from domain services into a single DTO")
        void shouldAggregateAllCounts() {
            when(userService.countAll()).thenReturn(100L);
            when(teamService.countAll()).thenReturn(20L);
            when(playerService.countOnboarded()).thenReturn(150L);
            when(teamService.countByStatus("PENDING")).thenReturn(3L);
            when(playerService.countByStatus("FREE_AGENT")).thenReturn(25L);
            when(eventQueryPort.countGamesByStatus("live")).thenReturn(2L);
            when(coachApplicationRepository.countPendingCoachApplications("APPLIED")).thenReturn(5L);
            when(playerService.countUnverified()).thenReturn(10L);
            when(eventQueryPort.countEvents()).thenReturn(4L);
            when(uniformRequestRepository.countByStatus(UniformRequestStatus.PENDING)).thenReturn(7L);

            DashboardStatsDTO stats = adminDashboardService.getDashboardStats();

            assertThat(stats.getTotalUsers()).isEqualTo(100L);
            assertThat(stats.getTotalTeams()).isEqualTo(20L);
            assertThat(stats.getTotalPlayers()).isEqualTo(150L);
            assertThat(stats.getPendingTeams()).isEqualTo(3L);
            assertThat(stats.getFreeAgents()).isEqualTo(25L);
            assertThat(stats.getActiveGames()).isEqualTo(2L);
            assertThat(stats.getPendingCoachApps()).isEqualTo(5L);
            assertThat(stats.getUnverifiedPlayers()).isEqualTo(10L);
            assertThat(stats.getTotalEvents()).isEqualTo(4L);
            assertThat(stats.getPendingUniformRequests()).isEqualTo(7L);
        }

        @Test
        @DisplayName("returns zero for all counts when domain services report empty")
        void shouldReturnAllZerosWhenEmpty() {
            when(userService.countAll()).thenReturn(0L);
            when(teamService.countAll()).thenReturn(0L);
            when(playerService.countOnboarded()).thenReturn(0L);
            when(teamService.countByStatus("PENDING")).thenReturn(0L);
            when(playerService.countByStatus("FREE_AGENT")).thenReturn(0L);
            when(eventQueryPort.countGamesByStatus("live")).thenReturn(0L);
            when(coachApplicationRepository.countPendingCoachApplications("APPLIED")).thenReturn(0L);
            when(playerService.countUnverified()).thenReturn(0L);
            when(eventQueryPort.countEvents()).thenReturn(0L);
            when(uniformRequestRepository.countByStatus(UniformRequestStatus.PENDING)).thenReturn(0L);

            DashboardStatsDTO stats = adminDashboardService.getDashboardStats();

            assertThat(stats.getTotalUsers()).isZero();
            assertThat(stats.getTotalTeams()).isZero();
            assertThat(stats.getTotalPlayers()).isZero();
        }
    }

    // ─── getRecentActivity() ───

    @Nested
    @DisplayName("getRecentActivity()")
    class GetRecentActivity {

        @Test
        @DisplayName("maps user fields to ActivityFeedItemDTO with type 'registration'")
        void shouldMapUsersToActivityFeedItems() {
            User user = User.builder()
                    .id(1L)
                    .email("player@test.com")
                    .firstName("Alice")
                    .lastName("Tremblay")
                    .role(UserRole.PLAYER)
                    .createdAt(LocalDateTime.of(2026, 4, 1, 10, 0))
                    .build();
            when(userService.findRecentRegistrations()).thenReturn(List.of(user));

            List<ActivityFeedItemDTO> feed = adminDashboardService.getRecentActivity();

            assertThat(feed).hasSize(1);
            ActivityFeedItemDTO item = feed.get(0);
            assertThat(item.getType()).isEqualTo("registration");
            assertThat(item.getName()).isEqualTo("Alice Tremblay");
            assertThat(item.getEmail()).isEqualTo("player@test.com");
            assertThat(item.getRole()).isEqualTo("PLAYER");
            assertThat(item.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 4, 1, 10, 0));
        }

        @Test
        @DisplayName("uses 'UNSET' role label when user role is null")
        void shouldHandleNullRoleAsUnset() {
            User user = User.builder()
                    .id(2L)
                    .email("new@test.com")
                    .firstName("Bob")
                    .lastName("Roy")
                    .role(null)
                    .createdAt(LocalDateTime.now())
                    .build();
            when(userService.findRecentRegistrations()).thenReturn(List.of(user));

            List<ActivityFeedItemDTO> feed = adminDashboardService.getRecentActivity();

            assertThat(feed).hasSize(1);
            assertThat(feed.get(0).getRole()).isEqualTo("UNSET");
        }

        @Test
        @DisplayName("trims name correctly when first name is null")
        void shouldHandleNullFirstName() {
            User user = User.builder()
                    .id(3L)
                    .email("noname@test.com")
                    .firstName(null)
                    .lastName("Lavoie")
                    .role(UserRole.COACH)
                    .createdAt(LocalDateTime.now())
                    .build();
            when(userService.findRecentRegistrations()).thenReturn(List.of(user));

            List<ActivityFeedItemDTO> feed = adminDashboardService.getRecentActivity();

            assertThat(feed.get(0).getName()).isEqualTo("Lavoie");
        }

        @Test
        @DisplayName("returns empty list when no recent users exist")
        void shouldReturnEmptyListWhenNoUsers() {
            when(userService.findRecentRegistrations()).thenReturn(List.of());

            List<ActivityFeedItemDTO> feed = adminDashboardService.getRecentActivity();

            assertThat(feed).isEmpty();
        }
    }
}
