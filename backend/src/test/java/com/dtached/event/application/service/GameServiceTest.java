package com.dtached.event.application.service;

import com.dtached.event.api.response.GameDTO;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.dtached.team.application.service.StaffService;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private GameMapper gameMapper;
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

        gameService.updateLivestream(1L, Map.of(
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
