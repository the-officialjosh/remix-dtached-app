package com.dtached.team.application.service;


import com.dtached.player.domain.entity.Player;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.shared.domain.enums.TeamStaffRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.TeamRequestService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.notification.port.NotificationPort;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

@ExtendWith(MockitoExtension.class)
class TeamRequestServiceTest {

    @Mock private TeamRequestRepository teamRequestRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    @Mock private UserService userService;
    @Mock private NotificationPort notificationPort;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private TeamAuthorizationHelper authHelper;
    @InjectMocks private TeamRequestService service;

    // ─── sendRequest ───

    @Test
    void sendRequest_shouldCreateTeamToPlayerRequest() {
        User coach = User.builder().id(1L).email("coach@test.com").build();
        Team team = Team.builder().id(10L).name("Lions").rosterLocked(false).build();
        TeamStaff staff = TeamStaff.builder().team(team).build();
        Player player = Player.builder().id(5L).status("FREE_AGENT").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
        when(playerRepository.findById(5L)).thenReturn(Optional.of(player));
        when(teamRequestRepository.save(any(TeamRequest.class))).thenAnswer(i -> {
            TeamRequest r = i.getArgument(0); r.setId(1L); return r;
        });

        TeamRequest result = service.sendRequest("coach@test.com", 5L);

        assertEquals("TEAM_TO_PLAYER", result.getDirection());
        assertEquals("PENDING", result.getStatus());
    }

    @Test
    void sendRequest_shouldRejectIfRosterLocked() {
        User coach = User.builder().id(1L).email("coach@test.com").build();
        Team team = Team.builder().id(10L).rosterLocked(true).build();
        TeamStaff staff = TeamStaff.builder().team(team).build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));

        assertThrows(IllegalStateException.class, () -> service.sendRequest("coach@test.com", 5L));
    }

    @Test
    void sendRequest_shouldRejectIfPlayerOnTeam() {
        User coach = User.builder().id(1L).email("coach@test.com").build();
        Team team = Team.builder().id(10L).rosterLocked(false).build();
        TeamStaff staff = TeamStaff.builder().team(team).build();
        Player player = Player.builder().id(5L).status("ON_TEAM").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamStaffRepository.findByUserId(1L)).thenReturn(List.of(staff));
        when(playerRepository.findById(5L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class, () -> service.sendRequest("coach@test.com", 5L));
    }

    // ─── acceptRequest ───

    @Test
    void acceptRequest_shouldJoinTeamAndRejectOthers() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Team team = Team.builder().id(10L).name("Lions").rosterLocked(false).build();
        Player player = Player.builder().id(5L).user(user).status("FREE_AGENT").build();
        TeamRequest request = TeamRequest.builder().id(1L).player(player).team(team).status("PENDING")
                .createdAt(LocalDateTime.now()).build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));
        when(teamRequestRepository.findByPlayerIdAndStatus(5L, "PENDING")).thenReturn(List.of());

        service.acceptRequest("player@test.com", 1L);

        assertEquals("ON_TEAM", player.getStatus());
        assertEquals(team, player.getTeam());
        assertEquals("ACCEPTED", request.getStatus());
        verify(rosterMovementRepository).save(any(RosterMovement.class));
    }

    @Test
    void acceptRequest_shouldRejectIfWrongPlayer() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(5L).build();
        Player otherPlayer = Player.builder().id(99L).build();
        TeamRequest request = TeamRequest.builder().id(1L).player(otherPlayer).build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class, () -> service.acceptRequest("player@test.com", 1L));
    }

    // ─── coachApproveRequest ───

    @Test
    void coachRequestsUseSelectedMembershipAndExcludeOutgoingInvites() {
        User coach = User.builder().id(1L).email("coach@test.com").build();
        Team team = Team.builder().id(20L).build();
        TeamStaff staff = TeamStaff.builder().team(team).build();
        when(userService.findByEmail(coach.getEmail())).thenReturn(coach);
        when(authHelper.requireStaffMember(1L, 20L)).thenReturn(staff);
        when(teamRequestRepository.findByTeamIdAndStatus(20L, "PENDING"))
                .thenReturn(List.of(TeamRequest.builder().team(team).direction("TEAM_TO_PLAYER").build()));

        assertTrue(service.getCoachPendingRequests(coach.getEmail(), 20L).isEmpty());
        verify(teamRequestRepository).findByTeamIdAndStatus(20L, "PENDING");
        verify(authHelper, never()).requireAnyTeamStaff(any());
    }

    @Test
    void coachDecisionsRequireHeadCoachOnTheRequestedTeam() {
        User coach = User.builder().id(1L).email("coach@test.com").build();
        Team team = Team.builder().id(20L).build();
        TeamRequest request = TeamRequest.builder().team(team).direction("PLAYER_TO_TEAM").build();
        when(userService.findByEmail(coach.getEmail())).thenReturn(coach);
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));
        when(authHelper.requireHeadCoach(1L, 20L)).thenThrow(new IllegalStateException("Wrong role"));

        assertThrows(IllegalStateException.class, () -> service.coachApproveRequest(coach.getEmail(), 1L));
        assertThrows(IllegalStateException.class, () -> service.coachRejectRequest(coach.getEmail(), 1L));
        verify(authHelper, times(2)).requireHeadCoach(1L, 20L);
        verify(teamRequestRepository, never()).save(any());
        verifyNoInteractions(playerRepository);
    }

    @Test
    void decliningAJoinRequestDoesNotLetALaterApprovalReverseTheDecision() {
        User coach = User.builder().id(1L).email("coach@test.com").build();
        TeamRequest request = TeamRequest.builder().team(Team.builder().id(20L).build())
                .direction("PLAYER_TO_TEAM").build();
        when(userService.findByEmail(coach.getEmail())).thenReturn(coach);
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        service.coachRejectRequest(coach.getEmail(), 1L);
        assertEquals("REJECTED", request.getStatus());
        assertThrows(IllegalStateException.class, () -> service.coachApproveRequest(coach.getEmail(), 1L));
        verify(teamRequestRepository).save(request);
    }

    // ─── rejectRequest ───

    @Test
    void rejectRequest_shouldUpdateStatus() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(5L).build();
        TeamRequest request = TeamRequest.builder().id(1L).player(player).build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        service.rejectRequest("player@test.com", 1L);

        assertEquals("REJECTED", request.getStatus());
    }
}
