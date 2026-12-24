package com.dtached.team.application.service;

import com.dtached.coach.domain.entity.CoachDivisionScope;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.api.response.PendingMembershipDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.coach.infrastructure.repository.CoachDivisionScopeRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.team.domain.event.CoachInvited;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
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
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;

/**
 * Unit tests for CoachMembershipService — the coach-side split of
 * the former MembershipService (#529).
 */
@ExtendWith(MockitoExtension.class)
class CoachMembershipServiceTest {

    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private CoachDivisionScopeRepository coachDivisionScopeRepository;
    @Mock private TeamDivisionRepository teamDivisionRepository;
    @Mock private UserService userService;
    @Mock private TeamService teamService;
    @Mock private TeamMapper teamMapper;
    @Mock private TeamAuthorizationHelper authHelper;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher events;

    @InjectMocks private CoachMembershipService service;

    private User buildUser(Long id, String email) {
        return User.builder()
                .id(id).email(email)
                .firstName("Grace").lastName("Hopper")
                .accountType(AccountType.COACH)
                .role(UserRole.COACH)
                .build();
    }

    private Team buildTeam(Long id) {
        return Team.builder().id(id).name("Tigers").teamTag("TIG").status("APPROVED").build();
    }

    // ─── joinTeamAsCoach() ───────────────────────────────────

    @Test
    void joinTeamAsCoach_createsPendingStaff_andPublishesCoachInvited() {
        User user = buildUser(3L, "c@test.com");
        Team team = buildTeam(1L);
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite").build();

        when(userService.findById(3L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);
        when(teamStaffRepository.findByUserIdAndTeamId(3L, 1L)).thenReturn(Optional.empty());
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> {
            TeamStaff s = i.getArgument(0); s.setId(42L); return s;
        });
        when(teamDivisionRepository.findById(7L)).thenReturn(Optional.of(div));

        TeamStaff result = service.joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of(7L));

        assertEquals(42L, result.getId());
        assertEquals("PENDING_APPROVAL", result.getStatus());
        verify(coachDivisionScopeRepository).save(any(CoachDivisionScope.class));
        verify(events).publishEvent(any(CoachInvited.class));
    }

    @Test
    void joinTeamAsCoach_rejectsPlayerAccountType() {
        User user = buildUser(3L, "p@test.com");
        user.setAccountType(AccountType.PLAYER);
        Team team = buildTeam(1L);
        when(userService.findById(3L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);

        assertThrows(IllegalStateException.class,
                () -> service.joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of()));
    }

    @Test
    void joinTeamAsCoach_rejectsIfAlreadyStaff() {
        User user = buildUser(3L, "c@test.com");
        Team team = buildTeam(1L);
        TeamStaff existing = TeamStaff.builder().id(99L).user(user).team(team).build();

        when(userService.findById(3L)).thenReturn(user);
        when(teamService.findById(1L)).thenReturn(team);
        when(teamStaffRepository.findByUserIdAndTeamId(3L, 1L)).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class,
                () -> service.joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of()));
    }

    // ─── approveCoachMembership() ────────────────────────────

    @Test
    void pendingQueueOnlyIncludesOutstandingRequestsEvenWhenIdsOverlap() {
        User actor = buildUser(1L, "head@example.test");
        Team team = buildTeam(10L);
        Player player = Player.builder().id(2L).membershipStatus("PENDING_APPROVAL").build();
        TeamStaff coach = TeamStaff.builder().id(2L).status("PENDING_APPROVAL").build();
        team.setPlayers(List.of(player, Player.builder().membershipStatus("ACTIVE").build()));
        team.setStaff(List.of(coach, TeamStaff.builder().status("ACTIVE").build()));
        when(teamService.findById(10L)).thenReturn(team);
        var p = new PendingMembershipDTO(2L, "player", "First", "Player", null);
        var c = new PendingMembershipDTO(2L, "coach", "Second", "Coach", "ASSISTANT_COACH");
        when(teamMapper.pendingPlayer(player)).thenReturn(p);
        when(teamMapper.pendingCoach(coach)).thenReturn(c);
        assertEquals(List.of(p, c), service.pendingMemberships(actor, 10L));
    }

    @Test
    void pendingQueueRequiresManagementOfTheRequestedTeam() {
        User actor = buildUser(1L, "assistant@example.test");
        doThrow(new AccessDeniedException("Not a manager")).when(authHelper)
                .requireManagerRole(eq(actor), eq(10L), anySet(), anyString());
        assertThrows(AccessDeniedException.class, () -> service.pendingMemberships(actor, 10L));
        verifyNoInteractions(teamService);
    }

    @Test
    void rejectionReleasesPendingCoachScopeButNeverRemovesActiveStaff() {
        User actor = buildUser(1L, "head@example.test");
        TeamStaff staff = TeamStaff.builder().id(2L).team(buildTeam(10L)).status("ACTIVE").build();
        when(teamStaffRepository.findById(2L)).thenReturn(Optional.of(staff));
        assertThrows(IllegalStateException.class, () -> service.rejectCoachMembership(2L, actor));
        verify(teamStaffRepository, never()).delete(any());
        staff.setStatus("PENDING_APPROVAL");
        service.rejectCoachMembership(2L, actor);
        verify(coachDivisionScopeRepository).deleteByTeamStaffId(2L);
        verify(teamStaffRepository).delete(staff);
    }

    @Test
    void approveCoachMembership_setsActive_andLogsAudit() {
        User approver = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        TeamStaff pending = TeamStaff.builder().id(42L).team(team).status("PENDING_APPROVAL").build();

        when(userService.findById(1L)).thenReturn(approver);
        when(teamStaffRepository.findById(42L)).thenReturn(Optional.of(pending));
        // authHelper.requireManagerRole does nothing (HEAD_COACH is in allowed set)

        service.approveCoachMembership(42L, 1L);

        assertEquals("ACTIVE", pending.getStatus());
        assertEquals(1L, pending.getApprovedByUserId());
        verify(auditService).logAction(eq("TEAM_STAFF"), eq(42L), eq("MEMBERSHIP_APPROVED"), any(), any(), any());
    }

    // ─── regenerateDivisionInviteCodes() ─────────────────────

    @Test
    void regenerateDivisionInviteCodes_headCoachOnly() {
        User user = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite")
                .playerCodeUseCount(3).coachCodeUseCount(2).build();
        TeamStaff staff = TeamStaff.builder().id(11L).user(user).team(team)
                .role(TeamStaffRole.HEAD_COACH).status("ACTIVE").build();

        when(userService.findByEmail("hc@test.com")).thenReturn(user);
        when(teamDivisionRepository.findById(7L)).thenReturn(Optional.of(div));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));

        service.regenerateDivisionInviteCodes(7L, "hc@test.com");

        assertEquals(0, div.getPlayerCodeUseCount());
        assertEquals(0, div.getCoachCodeUseCount());
        verify(teamDivisionRepository).save(div);
    }

    @Test
    void regenerateDivisionInviteCodes_rejectsAssistantCoach() {
        User user = buildUser(1L, "asst@test.com");
        Team team = buildTeam(10L);
        TeamDivision div = TeamDivision.builder().id(7L).team(team).name("Elite").build();
        TeamStaff staff = TeamStaff.builder().id(11L).user(user).team(team)
                .role(TeamStaffRole.ASSISTANT_COACH).status("ACTIVE").build();

        when(userService.findByEmail("asst@test.com")).thenReturn(user);
        when(teamDivisionRepository.findById(7L)).thenReturn(Optional.of(div));
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));

        assertThrows(IllegalStateException.class,
                () -> service.regenerateDivisionInviteCodes(7L, "asst@test.com"));
    }

    // ─── coachHasDivisionAccess() ────────────────────────────

    @Test
    void coachHasDivisionAccess_trueForHeadCoach() {
        TeamStaff hc = TeamStaff.builder().id(11L).role(TeamStaffRole.HEAD_COACH).build();
        when(teamStaffRepository.findById(11L)).thenReturn(Optional.of(hc));

        assertTrue(service.coachHasDivisionAccess(11L, 7L));
    }

    @Test
    void coachHasDivisionAccess_checksScopeForNonHeadCoach() {
        TeamStaff asst = TeamStaff.builder().id(11L).role(TeamStaffRole.ASSISTANT_COACH).build();
        when(teamStaffRepository.findById(11L)).thenReturn(Optional.of(asst));
        when(coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(11L, 7L)).thenReturn(true);

        assertTrue(service.coachHasDivisionAccess(11L, 7L));
    }

    // ─── updateManagedDivisions() ────────────────────────────

    @Test
    void updateManagedDivisions_rejectsNonManagerCoach() {
        User user = buildUser(1L, "asst@test.com");
        Team team = buildTeam(10L);
        TeamStaff targetStaff = TeamStaff.builder().id(42L).team(team).build();

        when(userService.findById(1L)).thenReturn(user);
        when(teamStaffRepository.findById(42L)).thenReturn(Optional.of(targetStaff));
        doThrow(new AccessDeniedException("Only head coaches or team managers can update division assignments"))
                .when(authHelper).requireManagerRole(eq(user), eq(10L), any(Set.class), any(String.class));

        assertThrows(AccessDeniedException.class,
                () -> service.updateManagedDivisions(1L, 42L, List.of(7L)));
    }
}
