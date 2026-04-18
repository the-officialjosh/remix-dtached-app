package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminGameService {

    private final GameRepository gameRepository;
    private final TeamRepository teamRepository;
    private final GameMapper gameMapper;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<GameDTO> getAllGames() {
        return gameMapper.toDTOList(gameRepository.findAll());
    }

    @Transactional
    public GameDTO createOrUpdateGame(GameDTO data) {
        boolean isNew = data.getId() == null;
        Game game;
        if (!isNew) {
            game = gameRepository.findById(data.getId())
                    .orElseThrow(() -> new RuntimeException("Game not found"));
        } else {
            game = new Game();
        }

        if (data.getHomeTeamId() != null) {
            game.setHomeTeam(teamRepository.findById(data.getHomeTeamId())
                    .orElseThrow(() -> new RuntimeException("Home team not found")));
        }
        if (data.getAwayTeamId() != null) {
            game.setAwayTeam(teamRepository.findById(data.getAwayTeamId())
                    .orElseThrow(() -> new RuntimeException("Away team not found")));
        }
        if (data.getField() != null) game.setField(data.getField());
        if (data.getType() != null) game.setType(data.getType());
        if (data.getStatus() != null) game.setStatus(data.getStatus());
        if (data.getHomeScore() != null) game.setHomeScore(data.getHomeScore());
        if (data.getAwayScore() != null) game.setAwayScore(data.getAwayScore());
        if (data.getStartTime() != null && !data.getStartTime().isBlank()) {
            try {
                game.setStartTime(LocalDateTime.parse(data.getStartTime().trim()));
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Invalid game start time");
            }
        }
        if (game.getStartTime() == null) game.setStartTime(LocalDateTime.now());

        Game saved = gameRepository.save(game);
        auditService.logAction("GAMES", saved.getId(), isNew ? "CREATE" : "UPDATE", null, null,
                "Admin " + (isNew ? "created" : "updated") + " game #" + saved.getId());
        return gameMapper.toDTO(saved);
    }
}
