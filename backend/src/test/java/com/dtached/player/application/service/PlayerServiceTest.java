package com.dtached.player.application.service;


import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;
import com.dtached.audit.infrastructure.repository.ReleaseRecordRepository;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.notification.port.NotificationPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamRequestRepository;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private ReleaseRecordRepository releaseRecordRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private NotificationPort notificationPort;
    @Mock private PlayerMapper playerMapper;
    @Mock private UserService userService;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamRequestRepository teamRequestRepository;
    @Mock private TeamService teamService;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    // Collaborators split out in W6 (issue #681).
    private PlayerVerificationService playerVerificationService;
    private PlayerFreeAgentService playerFreeAgentService;
    private PlayerProfileService playerProfileService;
    private PlayerService playerService;

    @BeforeEach
    void setUpFacade() {
        playerVerificationService = new PlayerVerificationService(playerRepository, userService);
        playerFreeAgentService = new PlayerFreeAgentService(
                playerRepository,
                releaseRecordRepository,
                rosterMovementRepository,
                notificationPort,
                playerMapper,
                userService
        );
        playerProfileService = new PlayerProfileService(playerRepository, playerMapper, userService);
        playerService = new PlayerService(
                playerRepository,
                releaseRecordRepository,
                rosterMovementRepository,
                notificationPort,
                playerMapper,
                userService,
                teamRepository,
                teamRequestRepository,
                teamService,
                playerDivisionAssignmentRepository,
                playerVerificationService,
                playerFreeAgentService,
                playerProfileService
        );
    }

    @Test
    void getMyPlayer_shouldReturnPlayerForUser() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).firstName("Test").build();
        PlayerDTO dto = new PlayerDTO();
        dto.setName("Test Player");

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);

        PlayerDTO result = playerService.getMyPlayer("player@test.com");

        assertEquals("Test Player", result.getName());
    }

    @Test
    void getMyPlayer_shouldThrowIfNoProfile() {
        User user = User.builder().id(1L).email("noprofile@test.com").build();
        when(userService.findByEmail("noprofile@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> playerService.getMyPlayer("noprofile@test.com"));
    }

    @Test
    void getFreeAgents_shouldReturnVerifiedOpenVisibleAgents() {
        Player agent = Player.builder()
                .id(1L).firstName("Free").lastName("Agent").position("QB")
                .status("FREE_AGENT").isVerified(true).openToOffers(true).freeAgentVisible(true)
                .build();
        PlayerSummaryDTO summary = PlayerSummaryDTO.builder().id(1L).firstName("Free").build();

        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisible("FREE_AGENT", true, true, true))
                .thenReturn(List.of(agent));
        when(playerMapper.toSummaryDTOList(List.of(agent))).thenReturn(List.of(summary));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents(null, false);

        assertEquals(1, result.size());
        assertEquals("Free", result.get(0).getFirstName());
    }

    @Test
    void getFreeAgents_shouldFilterByPosition() {
        Player qb = Player.builder().id(1L).firstName("QB").lastName("Player").position("QB")
                .status("FREE_AGENT").isVerified(true).openToOffers(true).freeAgentVisible(true).build();
        PlayerSummaryDTO summary = PlayerSummaryDTO.builder().id(1L).firstName("QB").build();

        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndFreeAgentVisibleAndPosition("FREE_AGENT", true, true, true, "QB"))
                .thenReturn(List.of(qb));
        when(playerMapper.toSummaryDTOList(List.of(qb))).thenReturn(List.of(summary));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents("QB", false);

        assertEquals(1, result.size());
    }

    @Test
    void toggleFreeAgentVisibility_shouldToggle() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).isVerified(true).openToOffers(false).build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        boolean result = playerService.toggleFreeAgentVisibility("player@test.com");

        assertTrue(result); // was false, toggled to true
    }

    @Test
    void toggleFreeAgentVisibility_shouldRejectUnverified() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).isVerified(false).build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> playerService.toggleFreeAgentVisibility("player@test.com"));
    }

    @Test
    void toggleFreeAgentVisibility_shouldRejectIfOnTeam() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Team team = Team.builder().id(1L).name("MyTeam").build();
        Player player = Player.builder().id(1L).user(user).isVerified(true).team(team).build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> playerService.toggleFreeAgentVisibility("player@test.com"));
    }

    // ─── findByUserEmail() ───

    @Test
    void findByUserEmail_returnsPlayer_whenUserAndPlayerExist() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(10L).firstName("Test").lastName("Player").build();

        when(userService.findByEmail("player@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        Player result = playerService.findByUserEmail("player@test.com");

        assertEquals(player, result);
    }

    @Test
    void findByUserEmail_throwsRuntimeException_whenUserNotFound() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        RuntimeException ex = assertThrows(UserNotFoundException.class,
                () -> playerService.findByUserEmail("nobody@test.com"));
        assertTrue(ex.getMessage().contains("User not found"));
    }

    @Test
    void findByUserEmail_throwsRuntimeException_whenPlayerProfileMissing() {
        User user = User.builder().id(99L).email("noProfile@test.com").build();
        when(userService.findByEmail("noProfile@test.com")).thenReturn(user);
        when(playerRepository.findFirstByUserId(99L)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> playerService.findByUserEmail("noProfile@test.com"));
        assertTrue(ex.getMessage().contains("No player profile found"));
    }

    // ─── Staff-dashboard hooks (#530) ───

    @Test
    void countAll_shouldDelegateToRepository() {
        when(playerRepository.count()).thenReturn(123L);

        assertEquals(123L, playerService.countAll());
    }

    @Test
    void countUnverified_shouldDelegateToRepository() {
        when(playerRepository.countByIsVerifiedFalse()).thenReturn(7L);

        assertEquals(7L, playerService.countUnverified());
    }

    @Test
    void findAll_shouldReturnRawEntities() {
        List<Player> players = List.of(Player.builder().id(1L).build());
        when(playerRepository.findAll()).thenReturn(players);

        assertSame(players, playerService.findAll());
    }

    @Test
    void findById_shouldReturnPlayer() {
        Player p = Player.builder().id(7L).build();
        when(playerRepository.findById(7L)).thenReturn(Optional.of(p));

        assertSame(p, playerService.findById(7L));
    }

    @Test
    void findById_shouldThrowWhenMissing() {
        when(playerRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> playerService.findById(999L));
    }

    @Test
    void verifyPlayerById_shouldSetVerifiedTrue() {
        Player player = Player.builder().id(1L).isVerified(false).build();
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));

        playerService.verifyPlayerById(1L);

        assertTrue(player.getIsVerified());
        verify(playerRepository).save(player);
    }

    @Test
    void verifyPlayerById_shouldThrowWhenPlayerNotFound() {
        when(playerRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> playerService.verifyPlayerById(999L));
        verify(playerRepository, never()).save(any());
    }
}
