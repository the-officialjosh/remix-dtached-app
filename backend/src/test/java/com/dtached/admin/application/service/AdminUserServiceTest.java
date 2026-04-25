package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.admin.api.response.AdminUserDTO;
import com.dtached.admin.api.response.AdminUserDetailDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Broader AdminUserService unit tests.
 * Password-reset-specific tests live in AdminUserServicePasswordResetTest.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AdminUserService")
class AdminUserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditService auditService;
    @Mock private com.dtached.auth.infrastructure.mapper.UserMapper userMapper;
    @Mock private com.dtached.notification.port.EmailPort emailPort;
    @Mock private com.dtached.notification.port.EmailLogPort emailLogPort;

    @InjectMocks private AdminUserService adminUserService;

    private User baseUser;

    @BeforeEach
    void setUp() {
        baseUser = User.builder()
                .id(1L)
                .email("user@test.com")
                .firstName("Jane")
                .lastName("Doe")
                .role(UserRole.PLAYER)
                .isActive(true)
                .emailConfirmed(true)
                .mustResetPassword(false)
                .build();
    }

    // ─── changeUserRole() ───

    @Nested
    @DisplayName("changeUserRole()")
    class ChangeUserRole {

        @Test
        @DisplayName("sets new role and persists via save")
        void shouldChangeRole() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

            adminUserService.changeUserRole(1L, UserRole.COACH, 99L);

            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(captor.capture());
            assertThat(captor.getValue().getRole()).isEqualTo(UserRole.COACH);
            verify(auditService).logAction(eq("USERS"), eq(1L), eq("ROLE_CHANGE"), any(), any(), anyString());
            verifyNoInteractions(emailPort);
        }

        @Test
        @DisplayName("sends staff onboarding email and logs it when promoting to STAFF")
        void shouldSendOnboardingEmailWhenPromotingToStaff() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

            adminUserService.changeUserRole(1L, UserRole.STAFF, 99L);

            verify(emailPort).sendStaffOnboarding("user@test.com", "Jane");
            verify(emailLogPort).logEmail(
                    anyString(),
                    eq("staff-onboarding"),
                    eq("user@test.com"),
                    eq("Jane Doe"),
                    eq(1L),
                    eq("Staff Access Granted — Dtached"),
                    eq("SENT"),
                    eq(null),
                    eq(99L));
        }

        @Test
        @DisplayName("does not re-send onboarding when role stays STAFF")
        void shouldNotResendWhenAlreadyStaff() {
            baseUser.setRole(UserRole.STAFF);
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

            adminUserService.changeUserRole(1L, UserRole.STAFF, 99L);

            verifyNoInteractions(emailPort);
            verifyNoInteractions(emailLogPort);
        }

        @Test
        @DisplayName("logs FAILED and swallows exception when email port throws")
        void shouldLogFailureWhenEmailThrows() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));
            doThrow(new RuntimeException("postmark down"))
                    .when(emailPort).sendStaffOnboarding(anyString(), anyString());

            adminUserService.changeUserRole(1L, UserRole.STAFF, 99L);

            verify(emailLogPort).logEmail(
                    anyString(),
                    eq("staff-onboarding"),
                    eq("user@test.com"),
                    anyString(),
                    eq(1L),
                    anyString(),
                    eq("FAILED"),
                    eq("postmark down"),
                    eq(99L));
        }

        @Test
        @DisplayName("throws RuntimeException when user not found")
        void shouldThrowWhenNotFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminUserService.changeUserRole(999L, UserRole.ADMIN, 99L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("User not found");
        }

        @Test
        @DisplayName("M.1 #822 — emits SLF4J warn when legacy TEAM_MANAGER role is assigned")
        @SuppressWarnings("deprecation")
        void shouldWarnOnDeprecatedTeamManagerAssignment() {
            ch.qos.logback.classic.Logger logger =
                    (ch.qos.logback.classic.Logger) LoggerFactory.getLogger(AdminUserService.class);
            ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender =
                    new ch.qos.logback.core.read.ListAppender<>();
            appender.start();
            logger.addAppender(appender);
            try {
                when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

                adminUserService.changeUserRole(1L, UserRole.TEAM_MANAGER, 99L);

                assertThat(appender.list)
                        .anySatisfy(evt -> {
                            assertThat(evt.getLevel()).isEqualTo(ch.qos.logback.classic.Level.WARN);
                            assertThat(evt.getFormattedMessage())
                                    .contains("DEPRECATED ROLE ASSIGNMENT")
                                    .contains("TEAM_MANAGER")
                                    .contains("user@test.com");
                        });
            } finally {
                logger.detachAppender(appender);
            }
        }
    }

    // ─── searchUsers() ───

    @Nested
    @DisplayName("searchUsers()")
    class SearchUsers {

        @Test
        @DisplayName("passes role and search term to repository and maps results")
        void shouldReturnMappedUsers() {
            List<User> users = List.of(baseUser);
            List<AdminUserDTO> dtos = List.of(AdminUserDTO.builder().email("user@test.com").build());
            when(userRepository.searchUsers("PLAYER", "jane")).thenReturn(users);
            when(userMapper.toAdminUserDTOList(users)).thenReturn(dtos);

            List<AdminUserDTO> results = adminUserService.searchUsers("PLAYER", "jane");

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getEmail()).isEqualTo("user@test.com");
            verify(userRepository).searchUsers("PLAYER", "jane");
            verify(userMapper).toAdminUserDTOList(users);
        }

        @Test
        @DisplayName("passes null role and null search when both inputs are blank")
        void shouldPassNullsForBlankInputs() {
            List<User> users = List.of(baseUser);
            List<AdminUserDTO> dtos = List.of(AdminUserDTO.builder().email("user@test.com").build());
            when(userRepository.searchUsers(null, null)).thenReturn(users);
            when(userMapper.toAdminUserDTOList(users)).thenReturn(dtos);

            List<AdminUserDTO> results = adminUserService.searchUsers("  ", "  ");

            assertThat(results).hasSize(1);
            verify(userRepository).searchUsers(null, null);
        }
    }

    // ─── activateUser() / deactivateUser() ───

    @Nested
    @DisplayName("activateUser() / deactivateUser()")
    class ActivateDeactivate {

        @Test
        @DisplayName("activateUser sets isActive to true")
        void shouldActivateUser() {
            baseUser.setIsActive(false);
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

            adminUserService.activateUser(1L);

            assertThat(baseUser.getIsActive()).isTrue();
            verify(userRepository).save(baseUser);
            verify(auditService).logAction(eq("USERS"), eq(1L), eq("ACTIVATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("deactivateUser sets isActive to false")
        void shouldDeactivateUser() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

            adminUserService.deactivateUser(1L);

            assertThat(baseUser.getIsActive()).isFalse();
            verify(userRepository).save(baseUser);
            verify(auditService).logAction(eq("USERS"), eq(1L), eq("DEACTIVATE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when user not found during activation")
        void shouldThrowWhenNotFoundOnActivate() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminUserService.activateUser(999L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("User not found");
        }
    }

    // ─── findUserForImpersonation() ───

    @Nested
    @DisplayName("findUserForImpersonation()")
    class FindUserForImpersonation {

        @Test
        @DisplayName("returns user entity when found")
        void shouldReturnUser() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));

            User result = adminUserService.findUserForImpersonation(1L);

            assertThat(result.getEmail()).isEqualTo("user@test.com");
        }

        @Test
        @DisplayName("throws RuntimeException when user not found")
        void shouldThrowWhenNotFound() {
            when(userRepository.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminUserService.findUserForImpersonation(404L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("User not found");
        }
    }

    // ─── resolveCallingAdmin() ───

    @Nested
    @DisplayName("resolveCallingAdmin()")
    class ResolveCallingAdmin {

        @Test
        @DisplayName("returns user when email resolves")
        void shouldReturnUserForKnownEmail() {
            when(userRepository.findByEmail("admin@test.com")).thenReturn(Optional.of(baseUser));

            User result = adminUserService.resolveCallingAdmin("admin@test.com");

            assertThat(result).isSameAs(baseUser);
        }

        @Test
        @DisplayName("returns null when email is null")
        void shouldReturnNullForNullEmail() {
            User result = adminUserService.resolveCallingAdmin(null);

            assertThat(result).isNull();
            verifyNoInteractions(userRepository);
        }

        @Test
        @DisplayName("returns null when email does not match any user")
        void shouldReturnNullWhenEmailNotFound() {
            when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

            User result = adminUserService.resolveCallingAdmin("ghost@test.com");

            assertThat(result).isNull();
        }
    }

    // ─── getUserDetail() ───

    @Nested
    @DisplayName("getUserDetail()")
    class GetUserDetail {

        @Test
        @DisplayName("builds full detail DTO including team memberships and player profile")
        void shouldBuildDetailWithTeamAndPlayerProfile() {
            Team team = Team.builder().id(10L).name("Storm FC").status("APPROVED").build();
            TeamStaff staff = TeamStaff.builder()
                    .id(1L)
                    .team(team)
                    .user(baseUser)
                    .role(TeamStaffRole.HEAD_COACH)
                    .build();
            Player player = Player.builder()
                    .id(5L)
                    .firstName("Jane")
                    .lastName("Doe")
                    .position("QB")
                    .status("ON_TEAM")
                    .isVerified(true)
                    .team(team)
                    .build();

            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));
            when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
            when(playerRepository.findByUser(baseUser)).thenReturn(Optional.of(player));

            AdminUserDetailDTO detail = adminUserService.getUserDetail(1L);

            assertThat(detail.getId()).isEqualTo(1L);
            assertThat(detail.getEmail()).isEqualTo("user@test.com");
            assertThat(detail.getTeamMemberships()).hasSize(1);
            assertThat(detail.getTeamMemberships().get(0).getTeamName()).isEqualTo("Storm FC");
            assertThat(detail.getTeamMemberships().get(0).getRole()).isEqualTo("HEAD_COACH");
            assertThat(detail.getPlayerProfile()).isNotNull();
            assertThat(detail.getPlayerProfile().getPosition()).isEqualTo("QB");
            assertThat(detail.getPlayerProfile().getIsVerified()).isTrue();
        }

        @Test
        @DisplayName("sets playerProfile to null when no player profile exists")
        void shouldSetNullPlayerProfileWhenAbsent() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));
            when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of());
            when(playerRepository.findByUser(baseUser)).thenReturn(Optional.empty());

            AdminUserDetailDTO detail = adminUserService.getUserDetail(1L);

            assertThat(detail.getPlayerProfile()).isNull();
            assertThat(detail.getTeamMemberships()).isEmpty();
        }
    }

    // ─── deleteUser() ───

    @Nested
    @DisplayName("deleteUser()")
    class DeleteUser {

        @Test
        @DisplayName("removes staff links, player profile, and user entity")
        void shouldDeleteUserWithRelatedData() {
            Player player = Player.builder().id(3L).firstName("Jane").lastName("Doe").build();
            TeamStaff staff = TeamStaff.builder().id(2L).build();

            when(userRepository.findById(1L)).thenReturn(Optional.of(baseUser));
            when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
            when(playerRepository.findByUser(baseUser)).thenReturn(Optional.of(player));

            adminUserService.deleteUser(1L);

            verify(teamStaffRepository).delete(staff);
            verify(playerRepository).delete(player);
            verify(userRepository).delete(baseUser);
            verify(auditService).logAction(eq("USERS"), eq(1L), eq("DELETE"), any(), any(), anyString());
        }

        @Test
        @DisplayName("throws RuntimeException when user not found")
        void shouldThrowWhenNotFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminUserService.deleteUser(999L))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("User not found");
        }
    }
}
