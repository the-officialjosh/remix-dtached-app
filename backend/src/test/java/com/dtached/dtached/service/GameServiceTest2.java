package com.dtached.dtached.service;

import com.dtached.dtached.dto.GameDTO;
import com.dtached.dtached.mapper.GameMapper;
import com.dtached.dtached.model.Game;
import com.dtached.dtached.repository.GameRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameServiceTest2 {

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
}
