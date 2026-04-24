package com.dtached.admin.application.service;


import com.dtached.admin.api.response.AdminGameDetailResponse;
import com.dtached.admin.api.response.AdminGameStatusHistoryEntry;
import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminGameService {

    private final GameRepository gameRepository;
    private final TeamRepository teamRepository;
    private final GameMapper gameMapper;
    private final AuditService auditService;
    private final GameStatusHistoryRepository gameStatusHistoryRepository;
    private final UserRepository userRepository;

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

    /**
     * Admin-only detail read for the game detail page (A.7 / #729). Returns
     * the strict superset of {@code PublicGameResponse} — public-safe score
     * data plus admin-only {@code notes}, forfeit flags, and a timeline that
     * carries {@code changedByUserId} for audit drill-through. Throws 404
     * when the game is missing or soft-deleted.
     */
    @Transactional(readOnly = true)
    public AdminGameDetailResponse getGameDetail(Long gameId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));
        EventDivision division = game.getDivision();
        return AdminGameDetailResponse.builder()
                .id(game.getId())
                .homeTeam(game.getHomeTeam() != null ? game.getHomeTeam().getName() : null)
                .awayTeam(game.getAwayTeam() != null ? game.getAwayTeam().getName() : null)
                .homeTeamId(game.getHomeTeam() != null ? game.getHomeTeam().getId() : null)
                .awayTeamId(game.getAwayTeam() != null ? game.getAwayTeam().getId() : null)
                .field(game.getField())
                .type(game.getType())
                .startTime(game.getStartTime())
                .status(game.getStatus())
                .homeScore(game.getHomeScore())
                .awayScore(game.getAwayScore())
                .possessionTeamId(game.getPossessionTeamId())
                .currentDown(game.getCurrentDown())
                .distance(game.getDistance())
                .yardLine(game.getYardLine())
                .period(game.getPeriod())
                .clockSeconds(game.getClockSeconds())
                .lastScoredAt(game.getLastScoredAt())
                .lastUpdatedAt(game.getLastUpdatedAt())
                .roundLabel(game.getRoundLabel())
                .gameNumber(game.getGameNumber())
                .divisionId(division != null ? division.getId() : null)
                .divisionName(division != null ? division.getName() : null)
                .notes(game.getNotes())
                .isForfeit(game.getIsForfeit())
                .forfeitTeamId(game.getForfeitTeamId())
                .statusHistory(loadAdminStatusHistory(gameId))
                .build();
    }

    private List<AdminGameStatusHistoryEntry> loadAdminStatusHistory(Long gameId) {
        List<GameStatusHistory> rows = gameStatusHistoryRepository
                .findByGameIdOrderByCreatedAtDesc(gameId);
        if (rows.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> userIds = rows.stream()
                .map(GameStatusHistory::getChangedByUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> nameById = userIds.isEmpty()
                ? Collections.emptyMap()
                : userRepository.findAllById(userIds).stream()
                        .collect(Collectors.toMap(User::getId, AdminGameService::formatUserName));
        return rows.stream()
                .map(row -> AdminGameStatusHistoryEntry.builder()
                        .id(row.getId())
                        .from(row.getFromStatus())
                        .to(row.getToStatus())
                        .changedAt(row.getCreatedAt())
                        .changedByUserId(row.getChangedByUserId())
                        .changedByName(row.getChangedByUserId() != null
                                ? nameById.get(row.getChangedByUserId())
                                : null)
                        .reason(row.getReason())
                        .build())
                .toList();
    }

    private static String formatUserName(User user) {
        String first = user.getFirstName();
        String last = user.getLastName();
        boolean hasFirst = first != null && !first.isBlank();
        boolean hasLast = last != null && !last.isBlank();
        if (hasFirst && hasLast) return first + " " + last;
        if (hasFirst) return first;
        if (hasLast) return last;
        return null;
    }
}
