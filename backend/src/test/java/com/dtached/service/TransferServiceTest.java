package com.dtached.service;

import com.dtached.model.*;
import com.dtached.repository.*;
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
class TransferServiceTest {

    @Mock private TeamRequestRepository requestRepo;
    @Mock private PlayerRepository playerRepo;
    @Mock private TeamRepository teamRepo;
    @Mock private UserRepository userRepo;
    @InjectMocks private TransferService transferService;

    private Player buildPlayer(Long id, Team team, String status) {
        return Player.builder().id(id).team(team).status(status).firstName("John").lastName("Doe").build();
    }

    private Team buildTeam(Long id, String name, String status) {
        return Team.builder().id(id).name(name).status(status).build();
    }

    // ─── requestTransfer() ───

    @Test
    void requestTransfer_shouldCreateTransferRequest() {
        Team oldTeam = buildTeam(1L, "Old Team", "APPROVED");
        Team newTeam = buildTeam(2L, "New Team", "APPROVED");
        Player player = buildPlayer(10L, oldTeam, "ON_TEAM");

        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findByTeamTag("ABC123")).thenReturn(Optional.of(newTeam));
        when(requestRepo.save(any())).thenAnswer(i -> i.getArgument(0));

        TeamRequest result = transferService.requestTransfer(10L, "abc123");

        assertEquals("TRANSFER", result.getRequestType());
        assertEquals("PENDING", result.getStatus());
        assertEquals(newTeam, result.getTeam());
        assertEquals(oldTeam, result.getFromTeam());
        assertEquals("PENDING_TRANSFER", player.getStatus());
    }

    @Test
    void requestTransfer_shouldRejectWhenPlayerNotOnTeam() {
        Player player = buildPlayer(10L, null, "FREE_AGENT");
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> transferService.requestTransfer(10L, "CODE"));
    }

    @Test
    void requestTransfer_shouldRejectWhenPlayerNotFound() {
        when(playerRepo.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> transferService.requestTransfer(999L, "CODE"));
    }

    @Test
    void requestTransfer_shouldRejectInvalidTeamTag() {
        Team team = buildTeam(1L, "Team", "APPROVED");
        Player player = buildPlayer(10L, team, "ON_TEAM");
        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findByTeamTag("BAD")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> transferService.requestTransfer(10L, "bad"));
    }

    @Test
    void requestTransfer_shouldRejectInactiveTargetTeam() {
        Team oldTeam = buildTeam(1L, "Old", "APPROVED");
        Team inactiveTeam = buildTeam(2L, "Inactive", "PENDING");
        Player player = buildPlayer(10L, oldTeam, "ON_TEAM");

        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findByTeamTag("CODE")).thenReturn(Optional.of(inactiveTeam));

        assertThrows(IllegalStateException.class,
                () -> transferService.requestTransfer(10L, "code"));
    }

    @Test
    void requestTransfer_shouldRejectTransferToSameTeam() {
        Team team = buildTeam(1L, "My Team", "APPROVED");
        Player player = buildPlayer(10L, team, "ON_TEAM");

        when(playerRepo.findById(10L)).thenReturn(Optional.of(player));
        when(teamRepo.findByTeamTag("CODE")).thenReturn(Optional.of(team));

        assertThrows(IllegalStateException.class,
                () -> transferService.requestTransfer(10L, "code"));
    }

    // ─── approveTransfer() ───

    @Test
    void approveTransfer_shouldMovePlayerToNewTeam() {
        Team newTeam = buildTeam(2L, "New Team", "APPROVED");
        Player player = buildPlayer(10L, buildTeam(1L, "Old", "APPROVED"), "PENDING_TRANSFER");

        TeamRequest request = TeamRequest.builder()
                .id(1L).team(newTeam).player(player)
                .requestType("TRANSFER").status("PENDING").build();

        when(requestRepo.findById(1L)).thenReturn(Optional.of(request));

        transferService.approveTransfer(1L);

        assertEquals(newTeam, player.getTeam());
        assertEquals("ON_TEAM", player.getStatus());
        assertEquals("APPROVED", request.getStatus());
        verify(playerRepo).save(player);
        verify(requestRepo).save(request);
    }

    @Test
    void approveTransfer_shouldRejectNonTransferRequest() {
        TeamRequest request = TeamRequest.builder()
                .id(1L).requestType("JOIN").status("PENDING").build();
        when(requestRepo.findById(1L)).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class,
                () -> transferService.approveTransfer(1L));
    }

    // ─── rejectTransfer() ───

    @Test
    void rejectTransfer_shouldResetPlayerStatus() {
        Player player = buildPlayer(10L, buildTeam(1L, "Team", "APPROVED"), "PENDING_TRANSFER");
        TeamRequest request = TeamRequest.builder()
                .id(1L).player(player).requestType("TRANSFER").status("PENDING").build();

        when(requestRepo.findById(1L)).thenReturn(Optional.of(request));

        transferService.rejectTransfer(1L);

        assertEquals("ON_TEAM", player.getStatus());
        assertEquals("REJECTED", request.getStatus());
    }

    // ─── getPendingTransfers() ───

    @Test
    void getPendingTransfers_shouldReturnList() {
        when(requestRepo.findByRequestTypeAndStatus("TRANSFER", "PENDING"))
                .thenReturn(List.of(TeamRequest.builder().id(1L).build()));

        assertEquals(1, transferService.getPendingTransfers().size());
    }

    // ─── getPlayerByEmail() ───

    @Test
    void getPlayerByEmail_returnsPlayer_whenUserAndPlayerExist() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = buildPlayer(10L, null, "FREE_AGENT");
        when(userRepo.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepo.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        Player result = transferService.getPlayerByEmail("player@test.com");

        assertEquals(player, result);
    }

    @Test
    void getPlayerByEmail_throwsRuntimeException_whenUserNotFound() {
        when(userRepo.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> transferService.getPlayerByEmail("nobody@test.com"));
        assertTrue(ex.getMessage().contains("User not found"));
    }

    @Test
    void getPlayerByEmail_throwsRuntimeException_whenPlayerProfileMissing() {
        User user = User.builder().id(99L).email("noProfile@test.com").build();
        when(userRepo.findByEmail("noProfile@test.com")).thenReturn(Optional.of(user));
        when(playerRepo.findFirstByUserId(99L)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> transferService.getPlayerByEmail("noProfile@test.com"));
        assertTrue(ex.getMessage().contains("No player profile"));
    }
}
