package com.dtached.service;

import com.dtached.dto.GameDTO;
import com.dtached.mapper.GameMapper;
import com.dtached.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GameService {

    private final GameRepository gameRepository;
    private final GameMapper gameMapper;

    public List<GameDTO> getGamesByType(String type) {
        return gameMapper.toDTOList(gameRepository.findByType(type));
    }

    public List<GameDTO> getAllGames() {
        return gameMapper.toDTOList(gameRepository.findAll());
    }
}
