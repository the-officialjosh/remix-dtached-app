package com.dtached.service;

import com.dtached.events.CoachInvited;
import com.dtached.model.*;
import com.dtached.model.enums.AccountType;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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
        when(teamService.findTeamById(1L)).thenReturn(team);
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
        when(teamService.findTeamById(1L)).thenReturn(team);

        assertThrows(IllegalStateException.class,
                () -> service.joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of()));
    }

    @Test
    void joinTeamAsCoach_rejectsIfAlreadyStaff() {
        User user = buildUser(3L, "c@test.com");
        Team team = buildTeam(1L);
        TeamStaff existing = TeamStaff.builder().id(99L).user(user).team(team).build();

        when(userService.findById(3L)).thenReturn(user);
        when(teamService.findTeamById(1L)).thenReturn(team);
        when(teamStaffRepository.findByUserIdAndTeamId(3L, 1L)).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class,
                () -> service.joinTeamAsCoach(3L, 1L, TeamStaffRole.ASSISTANT_COACH, List.of()));
    }

    // ─── approveCoachMembership() ────────────────────────────

    @Test
    void approveCoachMembership_setsActive_andLogsAudit() {
        User approver = buildUser(1L, "hc@test.com");
        Team team = buildTeam(10L);
        TeamStaff approverStaff = TeamStaff.builder().id(11L).user(approver).team(team)
                .role(TeamStaffRole.HEAD_COACH).status("ACTIVE").build();
        TeamStaff pending = TeamStaff.builder().id(42L).team(team).status("PENDING_APPROVAL").build();

        when(userService.findById(1L)).thenReturn(approver);
        when(teamStaffRepository.findById(42L)).thenReturn(Optional.of(pending));
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 10L)).thenReturn(Optional.of(approverStaff));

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
        TeamStaff actorStaff = TeamStaff.builder().id(11L).user(user).team(team)
                .role(TeamStaffRole.ASSISTANT_COACH).status("ACTIVE").build();

        when(userService.findById(1L)).thenReturn(user);
        when(teamStaffRepository.findById(42L)).thenReturn(Optional.of(targetStaff));
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 10L)).thenReturn(Optional.of(actorStaff));

        assertThrows(AccessDeniedException.class,
                () -> service.updateManagedDivisions(1L, 42L, List.of(7L)));
    }
}
