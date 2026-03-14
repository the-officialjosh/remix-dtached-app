package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

    @Mock private PlayerInterestRepository interestRepo;
    @Mock private PlayerRepository playerRepo;
    @Mock private TeamRepository teamRepo;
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
        Team team = buildTeam(1L, "Team A");
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "TEAM_TO_PLAYER"))
                .thenReturn(Optional.empty());
        when(interestRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        PlayerInterest result = matchingService.teamLikesPlayer(1L, 10L);

        assertEquals("TEAM_TO_PLAYER", result.getDirection());
        assertEquals("PENDING", result.getStatus());
    }

    @Test
    void teamLikesPlayer_shouldRejectNonFreeAgent() {
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "ON_TEAM", true);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> matchingService.teamLikesPlayer(1L, 10L));
    }

    @Test
    void teamLikesPlayer_shouldRejectUnverifiedPlayer() {
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "FREE_AGENT", false);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> matchingService.teamLikesPlayer(1L, 10L));
    }

    @Test
    void teamLikesPlayer_shouldRejectDuplicateInterest() {
        Team team = buildTeam(1L, "Team");
        Player player = buildPlayer(10L, "FREE_AGENT", true);
        when(teamRepo.findById(1L)).thenReturn(Optional.of(team));
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(interestRepo.findByTeamIdAndPlayerIdAndDirection(1L, 10L, "TEAM_TO_PLAYER"))
                .thenReturn(Optional.of(PlayerInterest.builder().build()));

        assertThrows(IllegalStateException.class,
                () -> matchingService.teamLikesPlayer(1L, 10L));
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
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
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
        when(interestRepo.findByTeamId(1L)).thenReturn(List.of());
        assertEquals(0, matchingService.getTeamInterests(1L).size());
    }
}
