package com.dtached.auth.application.security;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserEventScope;
import com.dtached.auth.infrastructure.repository.UserEventScopeRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.shared.domain.enums.UserEventScopeType;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("StaffPermissionEvaluator")
class StaffPermissionEvaluatorTest {

    @Mock private UserRepository userRepository;
    @Mock private UserEventScopeRepository userEventScopeRepository;
    @Mock private GameRepository gameRepository;
    @Mock private Authentication authentication;

    @InjectMocks private StaffPermissionEvaluator evaluator;

    private User adminUser;
    private User staffUser;
    private User playerUser;

    @BeforeEach
    void setUp() {
        adminUser = User.builder().id(1L).email("admin@test.com").role(UserRole.ADMIN).build();
        staffUser = User.builder().id(2L).email("staff@test.com").role(UserRole.STAFF).build();
        playerUser = User.builder().id(3L).email("player@test.com").role(UserRole.PLAYER).build();
    }

    @Nested
    @DisplayName("isStaffOrAdmin()")
    class IsStaffOrAdmin {

        @Test
        @DisplayName("returns true for ADMIN role")
        void allowsAdmin() {
            when(authentication.getName()).thenReturn("admin@test.com");
            when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
            assertThat(evaluator.isStaffOrAdmin(authentication)).isTrue();
        }

        @Test
        @DisplayName("returns true for STAFF role")
        void allowsStaff() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            assertThat(evaluator.isStaffOrAdmin(authentication)).isTrue();
        }

        @Test
        @DisplayName("returns false for PLAYER role")
        void deniesPlayer() {
            when(authentication.getName()).thenReturn("player@test.com");
            when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(playerUser));
            assertThat(evaluator.isStaffOrAdmin(authentication)).isFalse();
        }

        @Test
        @DisplayName("returns false when authentication is null")
        void deniesNullAuth() {
            assertThat(evaluator.isStaffOrAdmin(null)).isFalse();
        }

        @Test
        @DisplayName("returns false when user cannot be resolved")
        void deniesUnknownUser() {
            when(authentication.getName()).thenReturn("ghost@test.com");
            when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
            assertThat(evaluator.isStaffOrAdmin(authentication)).isFalse();
        }
    }

    @Nested
    @DisplayName("hasEventScope()")
    class HasEventScope {

        @Test
        @DisplayName("ADMIN bypasses scope lookup")
        void adminBypasses() {
            when(authentication.getName()).thenReturn("admin@test.com");
            when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
            assertThat(evaluator.hasEventScope(10L, "SCORER", authentication)).isTrue();
        }

        @Test
        @DisplayName("returns true when active scope exists")
        void allowsGrantedScope() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            when(userEventScopeRepository
                    .findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(eq(2L), eq(10L), eq(UserEventScopeType.SCORER)))
                    .thenReturn(List.of(UserEventScope.builder().build()));
            assertThat(evaluator.hasEventScope(10L, "SCORER", authentication)).isTrue();
        }

        @Test
        @DisplayName("returns false when no active scope exists")
        void deniesWhenNoScope() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            when(userEventScopeRepository
                    .findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(any(), any(), any()))
                    .thenReturn(List.of());
            assertThat(evaluator.hasEventScope(10L, "SCORER", authentication)).isFalse();
        }

        @Test
        @DisplayName("returns false for unknown scope name")
        void deniesUnknownScope() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            assertThat(evaluator.hasEventScope(10L, "BOGUS", authentication)).isFalse();
        }

        @Test
        @DisplayName("returns false for null eventId or scope")
        void deniesNulls() {
            assertThat(evaluator.hasEventScope(null, "SCORER", authentication)).isFalse();
            assertThat(evaluator.hasEventScope(10L, null, authentication)).isFalse();
        }
    }

    @Nested
    @DisplayName("canScoreGame() — C.12 / #814")
    class CanScoreGame {

        private Game gameFor(Long eventId) {
            TournamentEvent event = new TournamentEvent();
            event.setId(eventId);
            Game game = new Game();
            game.setId(42L);
            game.setEvent(event);
            return game;
        }

        @Test
        @DisplayName("ADMIN role bypasses per-event scope")
        void adminBypasses() {
            when(authentication.getName()).thenReturn("admin@test.com");
            when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(adminUser));
            assertThat(evaluator.canScoreGame(42L, authentication)).isTrue();
        }

        @Test
        @DisplayName("STAFF with SCORER scope on the event passes")
        void staffWithScorerScope() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            when(gameRepository.findById(42L)).thenReturn(Optional.of(gameFor(7L)));
            when(userEventScopeRepository.findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                    2L, 7L, UserEventScopeType.SCORER))
                    .thenReturn(List.of(UserEventScope.builder().build()));
            assertThat(evaluator.canScoreGame(42L, authentication)).isTrue();
        }

        @Test
        @DisplayName("STAFF with event-ADMIN scope passes even without SCORER")
        void staffWithEventAdminScope() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            when(gameRepository.findById(42L)).thenReturn(Optional.of(gameFor(7L)));
            when(userEventScopeRepository.findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                    2L, 7L, UserEventScopeType.SCORER))
                    .thenReturn(List.of());
            when(userEventScopeRepository.findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                    2L, 7L, UserEventScopeType.ADMIN))
                    .thenReturn(List.of(UserEventScope.builder().build()));
            assertThat(evaluator.canScoreGame(42L, authentication)).isTrue();
        }

        @Test
        @DisplayName("STAFF without SCORER/ADMIN scope is denied")
        void staffWithoutScopeDenied() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            when(gameRepository.findById(42L)).thenReturn(Optional.of(gameFor(7L)));
            when(userEventScopeRepository.findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                    any(), any(), any()))
                    .thenReturn(List.of());
            assertThat(evaluator.canScoreGame(42L, authentication)).isFalse();
        }

        @Test
        @DisplayName("PLAYER (coach) role is denied even with no lookups needed")
        void coachDenied() {
            when(authentication.getName()).thenReturn("player@test.com");
            when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(playerUser));
            when(gameRepository.findById(42L)).thenReturn(Optional.of(gameFor(7L)));
            when(userEventScopeRepository.findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                    any(), any(), any()))
                    .thenReturn(List.of());
            assertThat(evaluator.canScoreGame(42L, authentication)).isFalse();
        }

        @Test
        @DisplayName("missing game → denied")
        void missingGameDenied() {
            when(authentication.getName()).thenReturn("staff@test.com");
            when(userRepository.findByEmail("staff@test.com")).thenReturn(Optional.of(staffUser));
            when(gameRepository.findById(42L)).thenReturn(Optional.empty());
            assertThat(evaluator.canScoreGame(42L, authentication)).isFalse();
        }

        @Test
        @DisplayName("null gameId → denied")
        void nullGameDenied() {
            assertThat(evaluator.canScoreGame(null, authentication)).isFalse();
        }
    }
}
