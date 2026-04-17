package com.dtached.service;

import com.dtached.dto.*;
import com.dtached.exception.UserNotFoundException;
import com.dtached.mapper.MediaMapper;
import com.dtached.mapper.StaffMapper;
import com.dtached.model.*;
import com.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock private CoachApplicationRepository coachApplicationRepository;
    @Mock private EventRepository eventRepository;
    @Mock private GameRepository gameRepository;
    @Mock private MediaRepository mediaRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private MediaMapper mediaMapper;
    @Mock private StaffMapper staffMapper;
    @InjectMocks private StaffService staffService;

    // ─── updateLivestream() ───

    @Test
    void updateLivestream_shouldUpdateStreamUrl() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of("streamUrl", "https://twitch.tv/game"));

        assertEquals("https://twitch.tv/game", game.getStreamUrl());
        verify(gameRepository).save(game);
    }

    @Test
    void updateLivestream_shouldUpdateScores() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of(
                "homeScore", 21,
                "awayScore", 14,
                "status", "IN_PROGRESS"
        ));

        assertEquals(21, game.getHomeScore());
        assertEquals(14, game.getAwayScore());
        assertEquals("IN_PROGRESS", game.getStatus());
    }

    @Test
    void updateLivestream_shouldUpdateFieldPosition() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of(
                "currentDown", 3,
                "distance", "8",
                "yardLine", "OPP 35"
        ));

        assertEquals(3, game.getCurrentDown());
        assertEquals("8", game.getDistance());
        assertEquals("OPP 35", game.getYardLine());
    }

    @Test
    void updateLivestream_shouldThrowForNonExistentGame() {
        when(gameRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> staffService.updateLivestream(999L, Map.of()));
    }

    @Test
    void updateLivestream_shouldHandlePartialUpdate() {
        Game game = new Game();
        game.setStreamUrl("old-url");
        game.setHomeScore(7);
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        staffService.updateLivestream(1L, Map.of("awayScore", 3));

        assertEquals("old-url", game.getStreamUrl()); // unchanged
        assertEquals(7, game.getHomeScore()); // unchanged
        assertEquals(3, game.getAwayScore()); // updated
    }

    // ─── uploadMedia() ───

    @Test
    void uploadMedia_shouldSaveMediaWithPlayer() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        Player player = Player.builder().id(10L).build();
        when(userService.findByEmail("staff@test.com")).thenReturn(user);
        when(playerRepository.findById(10L)).thenReturn(Optional.of(player));
        when(mediaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(mediaMapper.toDTO(any())).thenReturn(MediaDTO.builder().url("url").build());

        MediaDTO result = staffService.uploadMedia("staff@test.com", Map.of(
                "url", "https://s3.com/photo.jpg",
                "type", "photo",
                "playerId", 10L
        ));

        assertNotNull(result);
        verify(mediaRepository).save(any());
    }

    @Test
    void uploadMedia_shouldSaveMediaWithTeam() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        Team team = Team.builder().id(5L).build();
        when(userService.findByEmail("staff@test.com")).thenReturn(user);
        when(teamRepository.findById(5L)).thenReturn(Optional.of(team));
        when(mediaRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(mediaMapper.toDTO(any())).thenReturn(MediaDTO.builder().build());

        staffService.uploadMedia("staff@test.com", Map.of("url", "https://s3.com/vid.mp4", "teamId", 5L));

        verify(mediaRepository).save(any());
    }

    @Test
    void uploadMedia_shouldThrowForUnknownUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> staffService.uploadMedia("nobody@test.com", Map.of("url", "x")));
    }

    // ─── getDashboard() ───

    @Test
    void getDashboard_shouldReturnAggregateCounts() {
        when(userRepository.count()).thenReturn(100L);
        when(teamRepository.count()).thenReturn(10L);
        when(playerRepository.count()).thenReturn(80L);
        when(gameRepository.count()).thenReturn(50L);
        when(playerRepository.countByIsVerifiedFalse()).thenReturn(5L);

        StaffDashboardDTO dto = staffService.getDashboard();

        assertEquals(100L, dto.getTotalUsers());
        assertEquals(10L, dto.getTotalTeams());
        assertEquals(80L, dto.getTotalPlayers());
        assertEquals(50L, dto.getTotalGames());
        assertEquals(5L, dto.getUnverifiedPlayers());
    }

    // ─── getPlayers() ───

    @Test
    void getPlayers_shouldReturnMappedList() {
        List<Player> players = List.of(Player.builder().id(1L).build());
        List<StaffPlayerDTO> dtos = List.of(StaffPlayerDTO.builder().id(1L).build());
        when(playerRepository.findAll()).thenReturn(players);
        when(staffMapper.toStaffPlayerDTOList(players)).thenReturn(dtos);

        List<StaffPlayerDTO> result = staffService.getPlayers();

        assertEquals(1, result.size());
        verify(staffMapper).toStaffPlayerDTOList(players);
    }

    // ─── getTeams() ───

    @Test
    void getTeams_shouldReturnMappedList() {
        List<Team> teams = List.of(Team.builder().id(1L).build());
        List<StaffTeamDTO> dtos = List.of(StaffTeamDTO.builder().id(1L).build());
        when(teamRepository.findAll()).thenReturn(teams);
        when(staffMapper.toStaffTeamDTOList(teams)).thenReturn(dtos);

        List<StaffTeamDTO> result = staffService.getTeams();

        assertEquals(1, result.size());
        verify(staffMapper).toStaffTeamDTOList(teams);
    }

    // ─── getGames() ───

    @Test
    void getGames_shouldReturnMappedList() {
        List<Game> games = List.of(new Game());
        List<StaffGameDTO> dtos = List.of(StaffGameDTO.builder().id(1L).build());
        when(gameRepository.findAll()).thenReturn(games);
        when(staffMapper.toStaffGameDTOList(games)).thenReturn(dtos);

        List<StaffGameDTO> result = staffService.getGames();

        assertEquals(1, result.size());
        verify(staffMapper).toStaffGameDTOList(games);
    }

    // ─── verifyPlayer() ───

    @Test
    void verifyPlayer_shouldSetVerifiedTrue() {
        Player player = Player.builder().id(1L).isVerified(false).build();
        when(playerRepository.findById(1L)).thenReturn(Optional.of(player));

        staffService.verifyPlayer(1L);

        assertTrue(player.getIsVerified());
        verify(playerRepository).save(player);
    }

    @Test
    void verifyPlayer_shouldThrowWhenPlayerNotFound() {
        when(playerRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> staffService.verifyPlayer(999L));
        verify(playerRepository, never()).save(any());
    }

    // ─── getCoachApplications() ───

    @Test
    void getCoachApplications_shouldReturnMappedList() {
        List<CoachApplication> apps = List.of(new CoachApplication());
        List<StaffCoachAppDTO> dtos = List.of(StaffCoachAppDTO.builder().id(1L).build());
        when(coachApplicationRepository.findAll()).thenReturn(apps);
        when(staffMapper.toStaffCoachAppDTOList(apps)).thenReturn(dtos);

        List<StaffCoachAppDTO> result = staffService.getCoachApplications();

        assertEquals(1, result.size());
        verify(staffMapper).toStaffCoachAppDTOList(apps);
    }

    // ─── getRecentActivity() ───

    @Test
    void getRecentActivity_shouldReturnTop10MappedList() {
        List<User> users = List.of(User.builder().id(1L).email("a@test.com").build());
        List<ActivityFeedItemDTO> dtos = List.of(
                ActivityFeedItemDTO.builder().type("registration").email("a@test.com").build());
        when(userRepository.findTop10ByOrderByCreatedAtDesc()).thenReturn(users);
        when(staffMapper.toRecentUserActivityDTOList(users)).thenReturn(dtos);

        List<ActivityFeedItemDTO> result = staffService.getRecentActivity();

        assertEquals(1, result.size());
        verify(staffMapper).toRecentUserActivityDTOList(users);
    }
}
