package com.dtached.team.application.service;

import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.team.domain.entity.TeamDivision;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.media.application.service.StorageService;
import com.dtached.player.infrastructure.repository.PlayerRepository;

@ExtendWith(MockitoExtension.class)
class TeamServiceTest {

    @Mock private TeamRepository teamRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserService userService;
    @Mock private TeamMapper teamMapper;
    @Mock private PaymentQueryService paymentQueryService;
    @Mock private StorageService storageService;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    @InjectMocks private TeamService teamService;

    private User mockUser() {
        return User.builder().id(1L).email("coach@test.com").firstName("Coach").lastName("Test").build();
    }

    private Team mockTeam() {
        return Team.builder().id(1L).name("Dtached").type("7v7").status("APPROVED")
                .teamTag("DTX-ABC123").rosterLocked(false).build();
    }

    @Test
    void paymentSummaryUsesTheRequestedMembershipAndKeepsTheLegacyDefault() {
        User coach = mockUser();
        TeamStaff first = TeamStaff.builder().team(mockTeam()).build();
        TeamStaff second = TeamStaff.builder().team(Team.builder().id(2L).build()).build();
        when(userService.findByEmail(coach.getEmail())).thenReturn(coach);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(first, second));
        when(teamStaffRepository.findByUserIdAndTeamId(1L, 2L)).thenReturn(Optional.of(second));

        teamService.getMyTeamPaymentSummary(coach.getEmail(), 2L);
        verify(paymentQueryService).getTeamPaymentSummary(2L);
        verify(paymentQueryService, never()).getTeamPaymentSummary(1L);
        teamService.getMyTeamPaymentSummary(coach.getEmail(), null);
        verify(paymentQueryService).getTeamPaymentSummary(1L);
    }

    @Test
    void paymentSummaryDoesNotFallBackWhenTheSelectedTeamIsUnavailable() {
        User coach = mockUser();
        when(userService.findByEmail(coach.getEmail())).thenReturn(coach);
        assertThrows(RuntimeException.class, () -> teamService.getMyTeamPaymentSummary(coach.getEmail(), 3L));
        verifyNoInteractions(paymentQueryService);
    }

    @Test
    void getTeamsByType_shouldDelegateToRepository() {
        Team team = mockTeam();
        TeamDTO dto = new TeamDTO();
        dto.setName("Dtached");
        when(teamRepository.findByType("7v7")).thenReturn(List.of(team));
        when(teamMapper.toDTOList(List.of(team))).thenReturn(List.of(dto));

        List<TeamDTO> result = teamService.getTeamsByType("7v7");

        assertEquals(1, result.size());
        assertEquals("Dtached", result.get(0).getName());
    }

    @Test
    void getMyTeam_shouldReturnTeamForCoach() {
        User user = mockUser();
        Team team = mockTeam();
        TeamStaff staff = TeamStaff.builder().user(user).team(team).role(TeamStaffRole.HEAD_COACH).build();
        TeamDTO dto = new TeamDTO();
        dto.setName("Dtached");

        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
        when(teamMapper.toDTO(team)).thenReturn(dto);

        TeamDTO result = teamService.getMyTeam("coach@test.com");

        assertEquals("Dtached", result.getName());
    }

    @Test
    void getMyTeam_shouldThrowIfNoTeamAssigned() {
        User user = mockUser();
        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of());

        assertThrows(RuntimeException.class, () -> teamService.getMyTeam("coach@test.com"));
    }

    @Test
    void lockRoster_shouldSetRosterLockedTrue() {
        User user = mockUser();
        Team team = mockTeam();
        TeamStaff staff = TeamStaff.builder().user(user).team(team).role(TeamStaffRole.HEAD_COACH).build();

        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
        when(teamRepository.save(any(Team.class))).thenReturn(team);

        teamService.lockRoster("coach@test.com");

        assertTrue(team.getRosterLocked());
        verify(teamRepository).save(team);
    }

    @Test
    void archiveTeam_shouldSetStatusArchived() {
        User user = mockUser();
        Team team = mockTeam();
        TeamStaff staff = TeamStaff.builder().user(user).team(team).role(TeamStaffRole.HEAD_COACH).build();

        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
        when(teamRepository.save(any(Team.class))).thenReturn(team);

        teamService.archiveTeam("coach@test.com");

        assertEquals("ARCHIVED", team.getStatus());
    }

    @Test
    void archiveTeam_shouldRejectNonHeadCoach() {
        User user = mockUser();
        Team team = mockTeam();
        TeamStaff staff = TeamStaff.builder().user(user).team(team).role(TeamStaffRole.ASSISTANT_COACH).build();

        when(userService.findByEmail("coach@test.com")).thenReturn(user);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));

        assertThrows(IllegalStateException.class, () -> teamService.archiveTeam("coach@test.com"));
    }

    @Test
    void restoreTeam_shouldSetStatusApproved() {
        Team team = mockTeam();
        team.setStatus("ARCHIVED");
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
        when(teamRepository.save(any(Team.class))).thenReturn(team);

        teamService.restoreTeam(1L);

        assertEquals("APPROVED", team.getStatus());
    }

    @Test
    void restoreTeam_shouldRejectNonArchivedTeam() {
        Team team = mockTeam(); // status = APPROVED
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));

        assertThrows(IllegalStateException.class, () -> teamService.restoreTeam(1L));
    }

    @Test
    void getTeamWithRoster_shouldExposeEveryActiveDivisionPerRosterPlayer() {
        // #962: a player with two ACTIVE assignments must surface BOTH divisions, and the
        // single divisionName must be deterministic (first sorted) — not an arbitrary get(0).
        Team team = mockTeam();
        PlayerDTO rosterPlayer = new PlayerDTO();
        rosterPlayer.setId(42L);
        TeamDTO dto = new TeamDTO();
        dto.setRoster(new java.util.ArrayList<>(List.of(rosterPlayer)));
        when(teamMapper.toDTO(team)).thenReturn(dto);

        TeamDivision u16 = TeamDivision.builder().name("U16").build();
        TeamDivision u14 = TeamDivision.builder().name("U14").build();
        // Returned in non-sorted order on purpose to prove the result never depends on get(0).
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(42L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of(
                        PlayerDivisionAssignment.builder().division(u16).build(),
                        PlayerDivisionAssignment.builder().division(u14).build()));

        TeamDTO result = teamService.getTeamWithRoster(team);

        PlayerDTO enriched = result.getRoster().get(0);
        assertEquals(List.of("U14", "U16"), enriched.getDivisionNames(),
                "every active division is exposed, sorted");
        assertEquals("U14", enriched.getDivisionName(),
                "primary name is deterministic (first sorted), not arbitrary get(0)");
    }
}
