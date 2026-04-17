package com.dtached.service;

import com.dtached.dto.ActivityFeedItemDTO;
import com.dtached.dto.DashboardStatsDTO;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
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

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminDashboardService")
class AdminDashboardServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private GameRepository gameRepository;
    @Mock private CoachApplicationRepository coachApplicationRepository;
    @Mock private EventRepository eventRepository;

    @InjectMocks private AdminDashboardService adminDashboardService;

    // ─── getDashboardStats() ───

    @Nested
    @DisplayName("getDashboardStats()")
    class GetDashboardStats {

        @Test
        @DisplayName("aggregates all counts from repositories into a single DTO")
        void shouldAggregateAllCounts() {
            when(userRepository.count()).thenReturn(100L);
            when(teamRepository.count()).thenReturn(20L);
            when(playerRepository.count()).thenReturn(150L);
            when(teamRepository.countByStatus("PENDING")).thenReturn(3L);
            when(playerRepository.countByStatus("FREE_AGENT")).thenReturn(25L);
            when(gameRepository.countByStatus("live")).thenReturn(2L);
            when(coachApplicationRepository.countByStatus("APPLIED")).thenReturn(5L);
            when(playerRepository.countByIsVerifiedFalse()).thenReturn(10L);
            when(eventRepository.count()).thenReturn(4L);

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
        }

        @Test
        @DisplayName("returns zero for all counts when repositories are empty")
        void shouldReturnAllZerosWhenEmpty() {
            when(userRepository.count()).thenReturn(0L);
            when(teamRepository.count()).thenReturn(0L);
            when(playerRepository.count()).thenReturn(0L);
            when(teamRepository.countByStatus("PENDING")).thenReturn(0L);
            when(playerRepository.countByStatus("FREE_AGENT")).thenReturn(0L);
            when(gameRepository.countByStatus("live")).thenReturn(0L);
            when(coachApplicationRepository.countByStatus("APPLIED")).thenReturn(0L);
            when(playerRepository.countByIsVerifiedFalse()).thenReturn(0L);
            when(eventRepository.count()).thenReturn(0L);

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
            when(userRepository.findTop10ByOrderByCreatedAtDesc()).thenReturn(List.of(user));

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
            when(userRepository.findTop10ByOrderByCreatedAtDesc()).thenReturn(List.of(user));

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
            when(userRepository.findTop10ByOrderByCreatedAtDesc()).thenReturn(List.of(user));

            List<ActivityFeedItemDTO> feed = adminDashboardService.getRecentActivity();

            assertThat(feed.get(0).getName()).isEqualTo("Lavoie");
        }

        @Test
        @DisplayName("returns empty list when no recent users exist")
        void shouldReturnEmptyListWhenNoUsers() {
            when(userRepository.findTop10ByOrderByCreatedAtDesc()).thenReturn(List.of());

            List<ActivityFeedItemDTO> feed = adminDashboardService.getRecentActivity();

            assertThat(feed).isEmpty();
        }
    }
}
