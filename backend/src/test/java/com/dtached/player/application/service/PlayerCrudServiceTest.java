package com.dtached.player.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.shared.domain.enums.Division;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Pins the behaviour of {@link PlayerCrudService} — extracted from
 * {@link PlayerService} in W6 (issue #681). Locks the registration
 * builder field propagation, self-lookup division enrichment, own-team
 * roster filtering, and dashboard delegates directly against the
 * split-out service so any drift is caught here (in addition to the
 * facade-level characterization tests).
 */
@ExtendWith(MockitoExtension.class)
class PlayerCrudServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private PlayerMapper playerMapper;
    @Mock private UserService userService;
    @Mock private TeamService teamService;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    @Mock private MinorPrivacyService minorPrivacyService;

    @InjectMocks private PlayerCrudService playerCrudService;

    @Test
    @DisplayName("registerPlayer — persists with trimmed names, auto tag, FREE_AGENT status")
    void registerPlayer_happy() {
        User user = User.builder().id(1L).email("p@test.com").build();
        PlayerRegistrationRequest req = PlayerRegistrationRequest.builder()
                .firstName("  Josh  ").lastName("  Ohl  ")
                .dob("1999-01-01").gender("M").position("QB")
                .preferredDivision(Division.ELITE)
                .build();
        Player saved = Player.builder().id(10L).firstName("Josh").lastName("Ohl").build();
        PlayerDTO dto = PlayerDTO.builder().id(10L).firstName("Josh").build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());
        when(playerRepository.save(any(Player.class))).thenReturn(saved);
        when(playerMapper.toDTO(saved)).thenReturn(dto);

        playerCrudService.registerPlayer("p@test.com", req);

        ArgumentCaptor<Player> captor = ArgumentCaptor.forClass(Player.class);
        verify(playerRepository).save(captor.capture());
        Player persisted = captor.getValue();
        assertEquals("Josh", persisted.getFirstName());
        assertEquals("Ohl", persisted.getLastName());
        assertEquals("FREE_AGENT", persisted.getStatus());
        assertNotNull(persisted.getPlayerTag());
        assertFalse(persisted.getPlayerTag().isBlank());
    }

    @Test
    @DisplayName("registerPlayer — invokes MinorPrivacyService.enforceMinorDefaults after save (D.6 #766)")
    void registerPlayer_invokesMinorPrivacyHook() {
        User user = User.builder().id(1L).email("p@test.com").build();
        PlayerRegistrationRequest req = PlayerRegistrationRequest.builder()
                .firstName("Kid").lastName("Player")
                .dob("2015-01-01").gender("M").position("WR")
                .preferredDivision(Division.U14)
                .build();
        Player saved = Player.builder().id(10L).dob("2015-01-01").build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());
        when(playerRepository.save(any(Player.class))).thenReturn(saved);
        when(playerMapper.toDTO(saved)).thenReturn(PlayerDTO.builder().id(10L).build());

        playerCrudService.registerPlayer("p@test.com", req);

        verify(minorPrivacyService).enforceMinorDefaults(saved);
    }

    @Test
    @DisplayName("registerPlayer — existing profile for user throws IllegalStateException")
    void registerPlayer_duplicate_throws() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player existing = Player.builder().id(9L).user(user).build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(existing));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> playerCrudService.registerPlayer("p@test.com",
                        PlayerRegistrationRequest.builder()
                                .firstName("A").lastName("B")
                                .dob("2000-01-01").gender("M").position("QB").build()));
        assertTrue(ex.getMessage().toLowerCase().contains("already"));
        verify(playerRepository, never()).save(any());
    }

    @Test
    @DisplayName("getMyPlayer — enriches divisionName from active assignment")
    void getMyPlayer_enrichesDivision() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).user(user).build();
        PlayerDTO dto = PlayerDTO.builder().id(10L).build();
        Team team = Team.builder().id(1L).name("T").build();
        TeamDivision division = TeamDivision.builder().team(team).name("U16").build();
        PlayerDivisionAssignment active = PlayerDivisionAssignment.builder()
                .player(player).division(division).status(DivisionAssignmentStatus.ACTIVE).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of(active));

        PlayerDTO result = playerCrudService.getMyPlayer("p@test.com");
        assertEquals("U16", result.getDivisionName());
    }

    @Test
    @DisplayName("resolveMyPlayer — prefers ACTIVE row over team-less stub")
    void resolveMyPlayer_preferActiveOverStub() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Sharks").build();
        Player stub = Player.builder().id(10L).user(user).team(null).build();
        Player active = Player.builder().id(11L).user(user).team(team)
                .membershipStatus("ACTIVE").build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(stub, active));
        when(playerMapper.toDTO(active)).thenReturn(PlayerDTO.builder().id(11L).build());
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(11L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        PlayerDTO result = playerCrudService.getMyPlayer("p@test.com");

        assertEquals(11L, result.getId());
    }

    @Test
    @DisplayName("resolveMyPlayer — falls back to first row when no team-bearing match")
    void resolveMyPlayer_fallsBackToFirstRow() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player stub = Player.builder().id(10L).user(user).team(null).build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(stub));
        when(playerMapper.toDTO(stub)).thenReturn(PlayerDTO.builder().id(10L).build());
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(anyLong(), any()))
                .thenReturn(List.of());

        PlayerDTO result = playerCrudService.getMyPlayer("p@test.com");

        assertEquals(10L, result.getId());
    }

    @Test
    @DisplayName("resolveMyPlayer — picks PENDING_APPROVAL over REJECTED")
    void resolveMyPlayer_picksPendingOverRejected() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Sharks").build();
        Player rejected = Player.builder().id(10L).user(user).team(team)
                .membershipStatus("REJECTED").build();
        Player pending = Player.builder().id(11L).user(user).team(team)
                .membershipStatus("PENDING_APPROVAL").build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(rejected, pending));
        when(playerMapper.toDTO(pending)).thenReturn(PlayerDTO.builder().id(11L).build());
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(11L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of());

        PlayerDTO result = playerCrudService.getMyPlayer("p@test.com");

        assertEquals(11L, result.getId());
    }

    @Test
    @DisplayName("getMyTeam — null team returns null, skips teamService")
    void getMyTeam_nullTeam_returnsNull() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).user(user).team(null).build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(player));

        assertNull(playerCrudService.getMyTeam("p@test.com"));
        verifyNoInteractions(teamService);
    }

    @Test
    @DisplayName("getMyTeam — filters roster by requester's active divisions")
    void getMyTeam_filtersByRequesterDivisions() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Sharks").build();
        Player me = Player.builder().id(10L).user(user).team(team).build();
        TeamDivision div = TeamDivision.builder().team(team).name("U16").build();
        PlayerDivisionAssignment myAssign = PlayerDivisionAssignment.builder()
                .player(me).division(div).status(DivisionAssignmentStatus.ACTIVE).build();

        PlayerDTO u16 = PlayerDTO.builder().id(11L).divisionName("U16").build();
        PlayerDTO u18 = PlayerDTO.builder().id(12L).divisionName("U18").build();
        TeamDTO rosterDto = TeamDTO.builder().id(2L).name("Sharks")
                .roster(new ArrayList<>(List.of(u16, u18))).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(me));
        when(teamService.getTeamWithRoster(team)).thenReturn(rosterDto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of(myAssign));

        TeamDTO result = playerCrudService.getMyTeam("p@test.com");
        assertEquals(1, result.getRoster().size());
        assertEquals(11L, result.getRoster().get(0).getId());
    }

    @Test
    @DisplayName("getMyTeam — keeps a teammate sharing ANY of multiple active divisions (#962)")
    void getMyTeam_keepsTeammateSharingAnyOfMultipleActiveDivisions() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Team team = Team.builder().id(2L).name("Sharks").build();
        Player me = Player.builder().id(10L).user(user).team(team).build();
        TeamDivision div = TeamDivision.builder().team(team).name("U16").build();
        PlayerDivisionAssignment myAssign = PlayerDivisionAssignment.builder()
                .player(me).division(div).status(DivisionAssignmentStatus.ACTIVE).build();

        // Teammate holds two active divisions; only the SECONDARY (U16) matches the requester.
        // The old single-divisionName filter (primary = U14) would have wrongly dropped them.
        PlayerDTO multi = PlayerDTO.builder().id(11L)
                .divisionName("U14").divisionNames(List.of("U14", "U16")).build();
        PlayerDTO other = PlayerDTO.builder().id(12L)
                .divisionName("U18").divisionNames(List.of("U18")).build();
        TeamDTO rosterDto = TeamDTO.builder().id(2L).name("Sharks")
                .roster(new ArrayList<>(List.of(multi, other))).build();

        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findByUserId(1L)).thenReturn(List.of(me));
        when(teamService.getTeamWithRoster(team)).thenReturn(rosterDto);
        when(playerDivisionAssignmentRepository.findByPlayerIdAndStatus(10L, DivisionAssignmentStatus.ACTIVE))
                .thenReturn(List.of(myAssign));

        TeamDTO result = playerCrudService.getMyTeam("p@test.com");
        assertEquals(1, result.getRoster().size());
        assertEquals(11L, result.getRoster().get(0).getId(),
                "teammate matched via secondary active division (U16), not just the primary");
    }

    @Test
    @DisplayName("getPlayerByTag — trims and uppercases before lookup")
    void getPlayerByTag_normalizes() {
        Player player = Player.builder().id(10L).playerTag("ABC-123").build();
        PlayerDTO dto = PlayerDTO.builder().id(10L).playerTag("ABC-123").build();
        when(playerRepository.findByPlayerTag("ABC-123")).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);

        PlayerDTO result = playerCrudService.getPlayerByTag("  abc-123  ");
        assertEquals("ABC-123", result.getPlayerTag());
        verify(playerRepository).findByPlayerTag("ABC-123");
    }

    @Test
    @DisplayName("getPlayerByTag — unknown tag throws with caller-supplied tag echoed")
    void getPlayerByTag_missing_throws() {
        when(playerRepository.findByPlayerTag("NOPE")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> playerCrudService.getPlayerByTag("nope"));
        assertTrue(ex.getMessage().contains("nope"));
    }

    @Test
    @DisplayName("findByUserEmail — uses findFirstByUserId")
    void findByUserEmail_usesFindFirst() {
        User user = User.builder().id(1L).email("p@test.com").build();
        Player player = Player.builder().id(10L).build();
        when(userService.findByEmail("p@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        playerCrudService.findByUserEmail("p@test.com");
        verify(playerRepository).findFirstByUserId(1L);
        verify(playerRepository, never()).findByUserId(anyLong());
    }

    @Test
    @DisplayName("count* methods delegate directly to repository")
    void countDelegates() {
        when(playerRepository.count()).thenReturn(42L);
        when(playerRepository.countByIsVerifiedFalse()).thenReturn(7L);
        when(playerRepository.countByStatus("FREE_AGENT")).thenReturn(11L);

        assertEquals(42L, playerCrudService.countAll());
        assertEquals(7L, playerCrudService.countUnverified());
        assertEquals(11L, playerCrudService.countByStatus("FREE_AGENT"));
    }

    @Test
    @DisplayName("findById — missing throws RuntimeException")
    void findById_missing_throws() {
        when(playerRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> playerCrudService.findById(404L));
    }
}
