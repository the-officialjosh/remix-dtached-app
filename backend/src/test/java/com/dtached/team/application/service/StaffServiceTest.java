package com.dtached.team.application.service;


import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.event.domain.entity.Game;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.auth.domain.entity.User;
import com.dtached.audit.api.response.ActivityFeedItemDTO;
import com.dtached.admin.api.response.StaffDashboardDTO;
import com.dtached.admin.api.response.StaffPlayerDTO;
import com.dtached.team.api.response.ScoringPlayerDTO;
import com.dtached.admin.api.response.StaffTeamDTO;
import com.dtached.admin.api.response.StaffGameDTO;
import com.dtached.admin.api.response.StaffCoachAppDTO;
import com.dtached.media.api.response.MediaDTO;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.team.infrastructure.mapper.StaffMapper;
import com.dtached.event.domain.entity.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.StaffService;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.coach.application.service.CoachApplicationService;
import com.dtached.event.application.service.EventService;
import com.dtached.event.application.service.GameService;
import com.dtached.media.application.service.MediaService;
import com.dtached.player.application.service.PlayerService;
import com.dtached.player.domain.entity.Player;

/**
 * Unit tests for StaffService after the #530 orchestrator refactor.
 *
 * <p>StaffService no longer touches repositories directly — it delegates
 * to the owning domain services (PlayerService, TeamService, GameService,
 * MediaService, EventService, CoachApplicationService, UserService). These
 * tests verify the delegation contract, not repository internals.
 */
@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock private PlayerService playerService;
    @Mock private TeamService teamService;
    @Mock private GameService gameService;
    @Mock private MediaService mediaService;
    @Mock private EventService eventService;
    @Mock private CoachApplicationService coachApplicationService;
    @Mock private UserService userService;
    @Mock private StaffMapper staffMapper;
    @InjectMocks private StaffService staffService;

    @Test
    void scoringRosterExcludesPendingPlayers() {
        Player rostered = Player.builder().id(1L).status("ON_TEAM").build();
        Player pending = Player.builder().id(2L).status("PENDING_JOIN").build();
        Team team = Team.builder().id(3L).players(List.of(rostered, pending)).build();
        var row = new ScoringPlayerDTO(1L, "Test", "Player", 7);
        when(teamService.findById(3L)).thenReturn(team);
        when(staffMapper.toScoringPlayerDTO(rostered)).thenReturn(row);
        assertEquals(List.of(row), staffService.scoringRoster(3L));
        verify(staffMapper, never()).toScoringPlayerDTO(pending);
    }

    // ─── updateLivestream() ───

    @Test
    void updateLivestream_shouldDelegateToGameService() {
        Map<String, Object> data = Map.of("streamUrl", "https://twitch.tv/game");

        staffService.updateLivestream(1L, data);

        verify(gameService).updateLivestream(1L, data);
    }

    // ─── uploadMedia() ───

    @Test
    void uploadMedia_shouldResolveAssociationsAndDelegate() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        Player player = Player.builder().id(10L).build();
        when(userService.findByEmail("staff@test.com")).thenReturn(user);
        when(playerService.findById(10L)).thenReturn(player);
        when(mediaService.createFromUrl(any(), any(), any(), any(), any()))
                .thenReturn(MediaDTO.builder().url("url").build());

        MediaDTO result = staffService.uploadMedia("staff@test.com", Map.of(
                "url", "https://s3.com/photo.jpg",
                "type", "photo",
                "playerId", 10L
        ));

        assertNotNull(result);
        verify(mediaService).createFromUrl(eq(user), eq(player), isNull(), isNull(), anyMap());
    }

    @Test
    void uploadMedia_shouldResolveTeamAssociation() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        Team team = Team.builder().id(5L).build();
        when(userService.findByEmail("staff@test.com")).thenReturn(user);
        when(teamService.findById(5L)).thenReturn(team);
        when(mediaService.createFromUrl(any(), any(), any(), any(), any()))
                .thenReturn(MediaDTO.builder().build());

        staffService.uploadMedia("staff@test.com", Map.of("url", "https://s3.com/vid.mp4", "teamId", 5L));

        verify(mediaService).createFromUrl(eq(user), isNull(), eq(team), isNull(), anyMap());
    }

    @Test
    void uploadMedia_shouldResolveEventAssociation() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        TournamentEvent event = new TournamentEvent();
        event.setId(7L);
        when(userService.findByEmail("staff@test.com")).thenReturn(user);
        when(eventService.findById(7L)).thenReturn(event);
        when(mediaService.createFromUrl(any(), any(), any(), any(), any()))
                .thenReturn(MediaDTO.builder().build());

        staffService.uploadMedia("staff@test.com", Map.of("url", "x", "eventId", 7L));

        verify(mediaService).createFromUrl(eq(user), isNull(), isNull(), eq(event), anyMap());
    }

    @Test
    void uploadMedia_shouldPassThroughRawData() {
        User user = User.builder().id(1L).email("staff@test.com").build();
        when(userService.findByEmail("staff@test.com")).thenReturn(user);
        when(mediaService.createFromUrl(any(), any(), any(), any(), any()))
                .thenReturn(MediaDTO.builder().build());

        Map<String, Object> data = Map.of("url", "u", "caption", "hi");
        staffService.uploadMedia("staff@test.com", data);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor =
                ArgumentCaptor.forClass(Map.class);
        verify(mediaService).createFromUrl(eq(user), isNull(), isNull(), isNull(), captor.capture());
        assertEquals(data, captor.getValue());
    }

    @Test
    void uploadMedia_shouldThrowForUnknownUser() {
        when(userService.findByEmail("nobody@test.com"))
                .thenThrow(new UserNotFoundException("User not found: nobody@test.com"));

        assertThrows(UserNotFoundException.class,
                () -> staffService.uploadMedia("nobody@test.com", Map.of("url", "x")));
        verify(mediaService, never()).createFromUrl(any(), any(), any(), any(), any());
    }

    // ─── getDashboard() ───

    @Test
    void getDashboard_shouldReturnAggregateCountsFromDomainServices() {
        when(userService.countAll()).thenReturn(100L);
        when(teamService.countAll()).thenReturn(10L);
        when(playerService.countAll()).thenReturn(80L);
        when(gameService.countAll()).thenReturn(50L);
        when(playerService.countUnverified()).thenReturn(5L);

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
        when(playerService.findAll()).thenReturn(players);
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
        when(teamService.findAll()).thenReturn(teams);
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
        when(gameService.findAll()).thenReturn(games);
        when(staffMapper.toStaffGameDTOList(games)).thenReturn(dtos);

        List<StaffGameDTO> result = staffService.getGames();

        assertEquals(1, result.size());
        verify(staffMapper).toStaffGameDTOList(games);
    }

    // ─── verifyPlayer() ───

    @Test
    void verifyPlayer_shouldDelegateToPlayerService() {
        staffService.verifyPlayer(1L);

        verify(playerService).verifyPlayerById(1L);
    }

    // ─── getCoachApplications() ───

    @Test
    void getCoachApplications_shouldReturnMappedList() {
        List<CoachApplication> apps = List.of(new CoachApplication());
        List<StaffCoachAppDTO> dtos = List.of(StaffCoachAppDTO.builder().id(1L).build());
        when(coachApplicationService.getAllApplications()).thenReturn(apps);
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
        when(userService.findRecentRegistrations()).thenReturn(users);
        when(staffMapper.toRecentUserActivityDTOList(users)).thenReturn(dtos);

        List<ActivityFeedItemDTO> result = staffService.getRecentActivity();

        assertEquals(1, result.size());
        verify(staffMapper).toRecentUserActivityDTOList(users);
    }
}
