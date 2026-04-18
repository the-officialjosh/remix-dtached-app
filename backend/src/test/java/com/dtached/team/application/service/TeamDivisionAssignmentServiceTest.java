package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.coach.infrastructure.repository.CoachDivisionScopeRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.team.application.service.TeamDivisionAssignmentService;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Unit tests for TeamDivisionAssignmentService — the team↔division split of
 * the former MembershipService (#529).
 */
@ExtendWith(MockitoExtension.class)
class TeamDivisionAssignmentServiceTest {

    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    @Mock private CoachDivisionScopeRepository coachDivisionScopeRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserService userService;
    @Mock private TeamService teamService;
    @Mock private TeamAuthorizationHelper authHelper;
    @Mock private AuditService auditService;

    @InjectMocks private TeamDivisionAssignmentService service;

    private User buildUser(Long id, String email) {
        return User.builder()
                .id(id).email(email)
                .accountType(AccountType.COACH)
                .role(UserRole.COACH)
                .build();
    }

    private Team buildTeam(Long id) {
        return Team.builder().id(id).name("Tigers").teamTag("TIG").build();
    }

    // ─── createDivision() ───────────────────────────────────

    @Test
    void createDivision_savesWithGeneratedInviteCodes() {
        Team team = buildTeam(1L);
        when(teamService.findById(1L)).thenReturn(team);
        when(teamDivisionRepository.save(any(TeamDivision.class))).thenAnswer(i -> {
            TeamDivision d = i.getArgument(0); d.setId(7L); return d;
        });

        TeamDivision result = service.createDivision(1L, "Elite", "Élite");

        assertEquals(7L, result.getId());
        assertEquals("Elite", result.getName());
        assertNotNull(result.getPlayerInviteCode());
        assertNotNull(result.getCoachInviteCode());
        assertEquals("ACTIVE", result.getStatus());
    }

    // ─── getTeamDivisions() ─────────────────────────────────

    @Test
    void getTeamDivisions_returnsActiveOnly() {
        TeamDivision d1 = TeamDivision.builder().id(1L).name("A").status("ACTIVE").build();
        when(teamDivisionRepository.findByTeamIdAndStatus(10L, "ACTIVE")).thenReturn(List.of(d1));

        List<TeamDivision> result = service.getTeamDivisions(10L);

        assertEquals(1, result.size());
        assertSame(d1, result.get(0));
    }

    // ─── deleteDivision() ───────────────────────────────────

    @Test
    void deleteDivision_headCoachOnly_cascadesAssignmentsAndScopes() {
        User actor = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite").build();

        when(userService.findById(1L)).thenReturn(actor);
        when(authHelper.requireDivisionOnTeam(7L, 10L)).thenReturn(div);
        // authHelper.requireManagerRole does nothing (HEAD_COACH is in allowed set)

        service.deleteDivision(10L, 7L, 1L);

        verify(playerDivisionAssignmentRepository).deleteByDivisionId(7L);
        verify(coachDivisionScopeRepository).deleteByDivisionId(7L);
        verify(teamDivisionRepository).delete(div);
        verify(auditService).logAction(eq("TEAM_DIVISIONS"), eq(7L), eq("DIVISION_DELETED"),
                any(), any(), any());
    }

    @Test
    void deleteDivision_rejectsAssistantCoach() {
        User actor = buildUser(1L, "asst@test.com");
        Team team = buildTeam(10L);
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite").build();

        when(userService.findById(1L)).thenReturn(actor);
        when(authHelper.requireDivisionOnTeam(7L, 10L)).thenReturn(div);
        doThrow(new AccessDeniedException("Only the Head Coach can delete divisions"))
                .when(authHelper).requireManagerRole(eq(actor), eq(10L), any(Set.class), any(String.class));

        assertThrows(AccessDeniedException.class, () -> service.deleteDivision(10L, 7L, 1L));
    }

    @Test
    void deleteDivision_rejectsWrongTeam() {
        User actor = buildUser(1L, "hc@test.com");

        when(userService.findById(1L)).thenReturn(actor);
        when(authHelper.requireDivisionOnTeam(7L, 10L))
                .thenThrow(new IllegalArgumentException("Division does not belong to this team"));

        assertThrows(IllegalArgumentException.class, () -> service.deleteDivision(10L, 7L, 1L));
    }

    // ─── getPlayersInDivision() ─────────────────────────────

    @Test
    void getPlayersInDivision_returnsOnlyActiveAssignments() {
        Player p1 = Player.builder().id(1L).firstName("A").build();
        Player p2 = Player.builder().id(2L).firstName("B").build();
        PlayerDivisionAssignment active = PlayerDivisionAssignment.builder()
                .player(p1).status(DivisionAssignmentStatus.ACTIVE).build();
        PlayerDivisionAssignment pending = PlayerDivisionAssignment.builder()
                .player(p2).status(DivisionAssignmentStatus.PENDING).build();

        when(playerDivisionAssignmentRepository.findByDivisionId(7L))
                .thenReturn(List.of(active, pending));

        List<Player> result = service.getPlayersInDivision(7L);

        assertEquals(1, result.size());
        assertSame(p1, result.get(0));
    }

    // ─── reassignPlayerDivision() ───────────────────────────

    @Test
    void reassignPlayerDivision_marksOldAssignmentsRemoved_andCreatesNewActive() {
        User actor = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        Player player = Player.builder().id(50L).team(team).build();
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite").build();
        TeamStaff hc = TeamStaff.builder().id(11L).user(actor).team(team)
                .role(TeamStaffRole.HEAD_COACH).status("ACTIVE").build();
        PlayerDivisionAssignment oldAssignment = PlayerDivisionAssignment.builder()
                .player(player).status(DivisionAssignmentStatus.ACTIVE).build();

        when(userService.findById(1L)).thenReturn(actor);
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));
        when(authHelper.requireDivisionOnTeam(7L, 10L)).thenReturn(div);
        // requireDivisionAssignmentAccess calls authHelper.requireActiveStaff; HEAD_COACH bypasses scope check
        when(authHelper.requireActiveStaff(1L, 10L)).thenReturn(hc);
        when(playerDivisionAssignmentRepository.findByPlayerId(50L)).thenReturn(List.of(oldAssignment));

        service.reassignPlayerDivision(50L, 7L, 1L);

        assertEquals(DivisionAssignmentStatus.REMOVED, oldAssignment.getStatus());
        verify(playerDivisionAssignmentRepository).save(any(PlayerDivisionAssignment.class));
    }

    @Test
    void reassignPlayerDivision_rejectsPlayerWithNoTeam() {
        User actor = buildUser(1L, "hc@test.com");
        Player player = Player.builder().id(50L).team(null).build();

        when(userService.findById(1L)).thenReturn(actor);
        when(playerRepository.findById(50L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> service.reassignPlayerDivision(50L, 7L, 1L));
    }
}
