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
import com.dtached.payment.application.service.PaymentService;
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
    @Mock private PaymentService paymentService;
    @Mock private StorageService storageService;

    @InjectMocks private TeamService teamService;

    private User mockUser() {
        return User.builder().id(1L).email("coach@test.com").firstName("Coach").lastName("Test").build();
    }

    private Team mockTeam() {
        return Team.builder().id(1L).name("Dtached").type("7v7").status("APPROVED")
                .teamTag("DTX-ABC123").rosterLocked(false).build();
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
}
