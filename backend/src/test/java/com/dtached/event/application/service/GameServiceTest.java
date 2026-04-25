package com.dtached.event.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.api.response.PublicGameStatusHistoryEntry;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private GameMapper gameMapper;
    @Mock private GameStatusHistoryRepository gameStatusHistoryRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private GameService gameService;

    @Test
    void getGamesByType_shouldReturnFilteredGames() {
        List<Game> games = List.of(new Game());
        List<GameDTO> dtos = List.of(GameDTO.builder().build());
        when(gameRepository.findByType("FLAG")).thenReturn(games);
        when(gameMapper.toDTOList(games)).thenReturn(dtos);

        List<GameDTO> result = gameService.getGamesByType("FLAG");

        assertEquals(1, result.size());
        verify(gameRepository).findByType("FLAG");
    }

    @Test
    void getGamesByType_shouldReturnEmptyForUnknownType() {
        when(gameRepository.findByType("UNKNOWN")).thenReturn(List.of());
        when(gameMapper.toDTOList(List.of())).thenReturn(List.of());

        assertEquals(0, gameService.getGamesByType("UNKNOWN").size());
    }

    @Test
    void getAllGames_shouldReturnAll() {
        List<Game> games = List.of(new Game(), new Game());
        List<GameDTO> dtos = List.of(GameDTO.builder().build(), GameDTO.builder().build());
        when(gameRepository.findAll()).thenReturn(games);
        when(gameMapper.toDTOList(games)).thenReturn(dtos);

        assertEquals(2, gameService.getAllGames().size());
    }

    @Test
    void getAllGames_shouldReturnEmptyWhenNoGames() {
        when(gameRepository.findAll()).thenReturn(List.of());
        when(gameMapper.toDTOList(List.of())).thenReturn(List.of());

        assertEquals(0, gameService.getAllGames().size());
    }

    // ─── countAll() / findAll() — staff dashboard hooks ───

    @Test
    void countAll_shouldDelegateToRepository() {
        when(gameRepository.count()).thenReturn(42L);

        assertEquals(42L, gameService.countAll());
    }

    @Test
    void findAll_shouldReturnRawEntities() {
        List<Game> games = List.of(new Game(), new Game());
        when(gameRepository.findAll()).thenReturn(games);

        assertSame(games, gameService.findAll());
    }

    // ─── updateLivestream() — moved from StaffService (#530) ───

    @Test
    void updateLivestream_shouldUpdateStreamUrl() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        gameService.updateLivestream(1L, Map.of("streamUrl", "https://twitch.tv/game"));

        assertEquals("https://twitch.tv/game", game.getStreamUrl());
        verify(gameRepository).save(game);
    }

    @Test
    void updateLivestream_shouldUpdateScores() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        // V118 enforces the canonical GameStatus enum vocabulary —
        // legacy free-form values (e.g. "IN_PROGRESS") are rejected with 400.
        gameService.updateLivestream(1L, Map.of(
                "homeScore", 21,
                "awayScore", 14,
                "status", "LIVE"
        ));

        assertEquals(21, game.getHomeScore());
        assertEquals(14, game.getAwayScore());
        assertEquals("LIVE", game.getStatus());
    }

    @Test
    void updateLivestream_shouldUpdateFieldPosition() {
        Game game = new Game();
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        gameService.updateLivestream(1L, Map.of(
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
                () -> gameService.updateLivestream(999L, Map.of()));
    }

    // ─── getPublicGame() — C.3 / #745 public scoreboard projection ───

    @Test
    void getPublicGame_shouldReturn404WhenMissing() {
        when(gameRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> gameService.getPublicGame(999L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void getPublicGame_shouldProjectScoreAndTimestamps() {
        Team home = Team.builder().name("Sharks").build();
        home.setId(11L);
        Team away = Team.builder().name("Wolves").build();
        away.setId(22L);
        LocalDateTime updated = LocalDateTime.of(2026, 4, 24, 15, 30);
        LocalDateTime scored = LocalDateTime.of(2026, 4, 24, 15, 25);
        Game game = Game.builder()
                .homeTeam(home).awayTeam(away)
                .type("7v7").status("LIVE")
                .homeScore(21).awayScore(14)
                .period(2).clockSeconds(480)
                .lastScoredAt(scored).lastUpdatedAt(updated)
                .build();
        game.setId(7L);
        when(gameRepository.findById(7L)).thenReturn(Optional.of(game));
        when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(7L)).thenReturn(List.of());

        PublicGameResponse resp = gameService.getPublicGame(7L);

        assertEquals(7L, resp.getId());
        assertEquals("Sharks", resp.getHomeTeam());
        assertEquals("Wolves", resp.getAwayTeam());
        assertEquals(11L, resp.getHomeTeamId());
        assertEquals(22L, resp.getAwayTeamId());
        assertEquals(21, resp.getHomeScore());
        assertEquals(14, resp.getAwayScore());
        assertEquals("LIVE", resp.getStatus());
        assertEquals(updated, resp.getLastUpdatedAt());
        assertEquals(scored, resp.getLastScoredAt());
        assertEquals(2, resp.getPeriod());
        assertEquals(480, resp.getClockSeconds());
        assertNotNull(resp.getStatusHistory());
        assertTrue(resp.getStatusHistory().isEmpty());
    }

    @Test
    void getPublicGame_shouldReturnStatusHistoryWithResolvedUserNames() {
        Team home = Team.builder().name("Sharks").build();
        home.setId(11L);
        Team away = Team.builder().name("Wolves").build();
        away.setId(22L);
        Game game = Game.builder().homeTeam(home).awayTeam(away).status("FINAL").build();
        game.setId(7L);

        GameStatusHistory row1 = GameStatusHistory.builder()
                .game(game).fromStatus("LIVE").toStatus("FINAL")
                .changedByUserId(50L).reason("final whistle").build();
        row1.setId(100L);
        row1.setCreatedAt(LocalDateTime.of(2026, 4, 24, 16, 0));
        GameStatusHistory row2 = GameStatusHistory.builder()
                .game(game).fromStatus("SCHEDULED").toStatus("LIVE")
                .changedByUserId(null).reason(null).build();
        row2.setId(99L);
        row2.setCreatedAt(LocalDateTime.of(2026, 4, 24, 15, 0));

        User u = new User();
        u.setId(50L);
        u.setFirstName("Alex");
        u.setLastName("Diallo");

        when(gameRepository.findById(7L)).thenReturn(Optional.of(game));
        when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(7L))
                .thenReturn(List.of(row1, row2));
        when(userRepository.findAllById(eq(Set.of(50L)))).thenReturn(List.of(u));

        PublicGameResponse resp = gameService.getPublicGame(7L);

        List<PublicGameStatusHistoryEntry> hist = resp.getStatusHistory();
        assertEquals(2, hist.size());
        assertEquals("LIVE", hist.get(0).getFrom());
        assertEquals("FINAL", hist.get(0).getTo());
        assertEquals("Alex Diallo", hist.get(0).getChangedByName());
        assertEquals("final whistle", hist.get(0).getReason());
        assertEquals("SCHEDULED", hist.get(1).getFrom());
        assertEquals("LIVE", hist.get(1).getTo());
        assertNull(hist.get(1).getChangedByName());
        assertNull(hist.get(1).getReason());
    }

    @Test
    void getPublicGame_emptyHistory_skipsUserLookup() {
        Team home = Team.builder().name("A").build();
        home.setId(1L);
        Team away = Team.builder().name("B").build();
        away.setId(2L);
        Game game = Game.builder().homeTeam(home).awayTeam(away).build();
        game.setId(5L);
        when(gameRepository.findById(5L)).thenReturn(Optional.of(game));
        when(gameStatusHistoryRepository.findByGameIdOrderByCreatedAtDesc(5L)).thenReturn(List.of());

        gameService.getPublicGame(5L);

        verify(userRepository, never()).findAllById(any(Collection.class));
    }

    @Test
    void updateLivestream_shouldHandlePartialUpdate() {
        Game game = new Game();
        game.setStreamUrl("old-url");
        game.setHomeScore(7);
        when(gameRepository.findById(1L)).thenReturn(Optional.of(game));

        gameService.updateLivestream(1L, Map.of("awayScore", 3));

        assertEquals("old-url", game.getStreamUrl()); // unchanged
        assertEquals(7, game.getHomeScore()); // unchanged
        assertEquals(3, game.getAwayScore()); // updated
    }
}
