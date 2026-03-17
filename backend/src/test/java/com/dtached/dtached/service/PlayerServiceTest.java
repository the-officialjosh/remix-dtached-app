package com.dtached.dtached.service;

import com.dtached.dtached.dto.PlayerDTO;
import com.dtached.dtached.dto.PlayerSummaryDTO;
import com.dtached.dtached.mapper.PlayerMapper;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.User;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private ReleaseRecordRepository releaseRecordRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private NotificationService notificationService;
    @Mock private PlayerMapper playerMapper;
    @Mock private UserRepository userRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamRequestRepository teamRequestRepository;
    @Mock private TeamService teamService;
    @Mock private PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    @InjectMocks private PlayerService playerService;

    @Test
    void getLeaderboard_shouldReturnMappedPlayers() {
        Player p = Player.builder().id(1L).firstName("John").lastName("Doe").build();
        PlayerDTO dto = new PlayerDTO();
        dto.setName("John Doe");

        when(playerRepository.findByTeamType("7v7")).thenReturn(List.of(p));
        when(playerMapper.toDTOList(List.of(p))).thenReturn(List.of(dto));

        List<PlayerDTO> result = playerService.getLeaderboard("7v7");

        assertEquals(1, result.size());
        assertEquals("John Doe", result.get(0).getName());
    }

    @Test
    void getMyPlayer_shouldReturnPlayerForUser() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).firstName("Test").build();
        PlayerDTO dto = new PlayerDTO();
        dto.setName("Test Player");

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerMapper.toDTO(player)).thenReturn(dto);

        PlayerDTO result = playerService.getMyPlayer("player@test.com");

        assertEquals("Test Player", result.getName());
    }

    @Test
    void getMyPlayer_shouldThrowIfNoProfile() {
        User user = User.builder().id(1L).email("noprofile@test.com").build();
        when(userRepository.findByEmail("noprofile@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> playerService.getMyPlayer("noprofile@test.com"));
    }

    @Test
    void getFreeAgents_shouldReturnVerifiedOpenAgents() {
        Player agent = Player.builder()
                .id(1L).firstName("Free").lastName("Agent").position("QB")
                .status("FREE_AGENT").isVerified(true).openToOffers(true)
                .build();

        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffers("FREE_AGENT", true, true))
                .thenReturn(List.of(agent));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents(null, false);

        assertEquals(1, result.size());
        assertEquals("Free", result.get(0).getFirstName());
    }

    @Test
    void getFreeAgents_shouldFilterByPosition() {
        Player qb = Player.builder().id(1L).firstName("QB").lastName("Player").position("QB")
                .status("FREE_AGENT").isVerified(true).openToOffers(true).build();

        when(playerRepository.findByStatusAndIsVerifiedAndOpenToOffersAndPosition("FREE_AGENT", true, true, "QB"))
                .thenReturn(List.of(qb));

        List<PlayerSummaryDTO> result = playerService.getFreeAgents("QB", false);

        assertEquals(1, result.size());
    }

    @Test
    void toggleFreeAgentVisibility_shouldToggle() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).isVerified(true).openToOffers(false).build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        boolean result = playerService.toggleFreeAgentVisibility("player@test.com");

        assertTrue(result); // was false, toggled to true
    }

    @Test
    void toggleFreeAgentVisibility_shouldRejectUnverified() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).isVerified(false).build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> playerService.toggleFreeAgentVisibility("player@test.com"));
    }

    @Test
    void toggleFreeAgentVisibility_shouldRejectIfOnTeam() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Team team = Team.builder().id(1L).name("MyTeam").build();
        Player player = Player.builder().id(1L).user(user).isVerified(true).team(team).build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        assertThrows(IllegalStateException.class,
                () -> playerService.toggleFreeAgentVisibility("player@test.com"));
    }
}
