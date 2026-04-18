package com.dtached.event.application.service;


import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerInterest;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerInterestRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerInterest;
import com.dtached.player.infrastructure.repository.PlayerInterestRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

    @Mock private PlayerInterestRepository interestRepo;
    @Mock private PlayerRepository playerRepo;
    @Mock private TeamRepository teamRepo;
    @Mock private UserService userService;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private RosterMovementRepository rosterMovementRepo;
    @InjectMocks private MatchingService matchingService;

    private Player buildPlayer(Long id, String status, boolean verified) {
        return Player.builder().id(id).status(status).isVerified(verified)
                .firstName("Test").lastName("Player").build();
    }

    private Team buildTeam(Long id, String name) {
        return Team.builder().id(id).name(name).status("APPROVED").build();
    }

    // ─── teamLikesPlayer() ───

    @Test
    void teamLikesPlayer_shouldCreateInterest() {
        User coach = User.builder().id(99L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = buildTeam(1L, "Team A");
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        TeamStaff staff = TeamStaff.builder().id(5L).user(coach).team(team).status("ACTIVE").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 1L)).thenReturn(Optional.of(staff));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "TEAM_TO_PLAYER"))
                .thenReturn(Optional.empty());
        when(interestRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        PlayerInterest result = matchingService.teamLikesPlayer("coach@test.com", 1L, 10L);

        assertEquals("TEAM_TO_PLAYER", result.getDirection());
        assertEquals("PENDING", result.getStatus());
    }

    @Test
    void teamLikesPlayer_shouldRejectNonFreeAgent() {
        User coach = User.builder().id(99L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "ON_TEAM", true);
        TeamStaff staff = TeamStaff.builder().id(5L).user(coach).team(team).status("ACTIVE").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 1L)).thenReturn(Optional.of(staff));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> matchingService.teamLikesPlayer("coach@test.com", 1L, 10L));
    }

    @Test
    void teamLikesPlayer_shouldRejectUnverifiedPlayer() {
        User coach = User.builder().id(99L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "FREE_AGENT", false);
        TeamStaff staff = TeamStaff.builder().id(5L).user(coach).team(team).status("ACTIVE").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 1L)).thenReturn(Optional.of(staff));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> matchingService.teamLikesPlayer("coach@test.com", 1L, 10L));
    }

    @Test
    void teamLikesPlayer_shouldRejectDuplicateInterest() {
        User coach = User.builder().id(99L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        TeamStaff staff = TeamStaff.builder().id(5L).user(coach).team(team).status("ACTIVE").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 1L)).thenReturn(Optional.of(staff));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "TEAM_TO_PLAYER"))
                .thenReturn(Optional.of(PlayerInterest.builder().build()));

        assertThrows(IllegalStateException.class,
                () -> matchingService.teamLikesPlayer("coach@test.com", 1L, 10L));
    }

    @Test
    void teamLikesPlayer_shouldRejectCoachForUnmanagedTeam() {
        User coach = User.builder().id(99L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = buildTeam(1L, "Team");

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> matchingService.teamLikesPlayer("coach@test.com", 1L, 10L));
    }

    // ─── playerLikesTeam() ───

    @Test
    void playerLikesTeam_shouldCreateInterest() {
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        Team team = buildTeam(1L, "Team");
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "PLAYER_TO_TEAM"))
                .thenReturn(Optional.empty());
        when(interestRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        PlayerInterest result = matchingService.playerLikesTeam(10L, 1L);

        assertEquals("PLAYER_TO_TEAM", result.getDirection());
    }

    @Test
    void playerLikesTeam_shouldRejectNonFreeAgent() {
        Player player = buildPlayer(10L, "ON_TEAM", true);
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findById(1L)).thenReturn(Optional.of(buildTeam(1L, "T")));

        assertThrows(IllegalStateException.class,
                () -> matchingService.playerLikesTeam(10L, 1L));
    }

    // ─── adminApproveMatch() ───

    @Test
    void adminApproveMatch_shouldAssignPlayerToTeam() {
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "PENDING_MATCH", true);
        PlayerInterest interest = PlayerInterest.builder()
                .id(1L).team(team).player(player).direction("TEAM_TO_PLAYER").status("MATCHED").build();

        when(interestRepo.findById(1L)).thenReturn(Optional.of(interest));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "PLAYER_TO_TEAM"))
                .thenReturn(Optional.of(PlayerInterest.builder().id(2L).status("MATCHED").build()));

        matchingService.adminApproveMatch(1L);

        assertEquals(team, player.getTeam());
        assertEquals("ON_TEAM", player.getStatus());
        assertEquals("APPROVED", interest.getStatus());
        verify(rosterMovementRepo).save(any());
    }

    @Test
    void adminApproveMatch_shouldRejectNonMatched() {
        PlayerInterest interest = PlayerInterest.builder()
                .id(1L).status("PENDING").build();
        when(interestRepo.findById(1L)).thenReturn(Optional.of(interest));

        assertThrows(IllegalStateException.class,
                () -> matchingService.adminApproveMatch(1L));
    }

    // ─── adminRejectMatch() ───

    @Test
    void adminRejectMatch_shouldResetPlayerStatus() {
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "PENDING_MATCH", true);
        PlayerInterest interest = PlayerInterest.builder()
                .id(1L).team(team).player(player).direction("TEAM_TO_PLAYER").status("MATCHED").build();

        when(interestRepo.findById(1L)).thenReturn(Optional.of(interest));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "PLAYER_TO_TEAM"))
                .thenReturn(Optional.of(PlayerInterest.builder().id(2L).status("MATCHED").build()));

        matchingService.adminRejectMatch(1L);

        assertEquals("FREE_AGENT", player.getStatus());
        assertEquals("REJECTED", interest.getStatus());
    }

    // ─── Query methods ───

    @Test
    void getMutualMatches_shouldReturnMatched() {
        when(interestRepo.findByStatus("MATCHED")).thenReturn(List.of(PlayerInterest.builder().build()));
        assertEquals(1, matchingService.getMutualMatches().size());
    }

    @Test
    void getPlayerInterests_shouldReturnList() {
        when(interestRepo.findByPlayerId(10L)).thenReturn(List.of());
        assertEquals(0, matchingService.getPlayerInterests(10L).size());
    }

    @Test
    void getTeamInterests_shouldReturnList() {
        User coach = User.builder().id(99L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = buildTeam(1L, "Team");
        TeamStaff staff = TeamStaff.builder().id(5L).user(coach).team(team).status("ACTIVE").build();

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(99L, 1L)).thenReturn(Optional.of(staff));
        when(interestRepo.findByTeamId(1L)).thenReturn(List.of());
        assertEquals(0, matchingService.getTeamInterests("coach@test.com", 1L).size());
    }

    // ─── playerLikesTeamByEmail() ───

    @Test
    void playerLikesTeamByEmail_shouldResolveAndDelegate() {
        User user = User.builder().id(5L).email("player@test.com").build();
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        Team team = buildTeam(1L, "Team");

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepo.findFirstByUserId(5L)).thenReturn(Optional.of(player));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "PLAYER_TO_TEAM"))
                .thenReturn(Optional.empty());
        when(interestRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        PlayerInterest result = matchingService.playerLikesTeamByEmail("player@test.com", 1L);

        assertEquals("PLAYER_TO_TEAM", result.getDirection());
    }

    @Test
    void playerLikesTeamByEmail_shouldThrowWhenUserNotFound() {
        when(userService.findByEmail("ghost@test.com"))
                .thenThrow(new UserNotFoundException("User not found: ghost@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> matchingService.playerLikesTeamByEmail("ghost@test.com", 1L));
    }

    @Test
    void playerLikesTeamByEmail_shouldThrowWhenNoPlayerProfile() {
        User user = User.builder().id(5L).email("player@test.com").build();
        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepo.findFirstByUserId(5L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> matchingService.playerLikesTeamByEmail("player@test.com", 1L));
    }

    // ─── getPlayerInterestsByEmail() ───

    @Test
    void getPlayerInterestsByEmail_shouldReturnInterestsForPlayer() {
        User user = User.builder().id(5L).email("player@test.com").build();
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        PlayerInterest interest = PlayerInterest.builder().id(1L).direction("PLAYER_TO_TEAM").build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepo.findFirstByUserId(5L)).thenReturn(Optional.of(player));
        when(interestRepo.findByPlayerId(10L)).thenReturn(List.of(interest));

        List<PlayerInterest> result = matchingService.getPlayerInterestsByEmail("player@test.com");

        assertEquals(1, result.size());
        assertEquals("PLAYER_TO_TEAM", result.get(0).getDirection());
    }

    @Test
    void getPlayerInterestsByEmail_shouldThrowWhenUserNotFound() {
        when(userService.findByEmail("ghost@test.com"))
                .thenThrow(new UserNotFoundException("User not found: ghost@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> matchingService.getPlayerInterestsByEmail("ghost@test.com"));
    }
}
