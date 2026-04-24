package com.dtached.event.application.service;

import com.dtached.event.api.response.GameDTO;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import com.dtached.team.infrastructure.mapper.StaffMapper;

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

    /** Total game count — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countAll() {
        return gameRepository.count();
    }

    /**
     * Returns all game entities for staff/admin list views.
     * Callers map to their own DTO shape (e.g. StaffGameDTO via StaffMapper).
     */
    @Transactional(readOnly = true)
    public List<Game> findAll() {
        return gameRepository.findAll();
    }

    /**
     * Apply a partial livestream/live-score update to a game.
     * Only the keys present in {@code data} are updated — missing keys are
     * left untouched. Recognised keys: {@code streamUrl, status, homeScore,
     * awayScore, possessionTeamId, currentDown, distance, yardLine}.
     *
     * <p>The raw {@code Map<String, Object>} shape is preserved to keep
     * the existing /api/staff/games/{id}/livestream contract unchanged
     * (see issue #530 acceptance — same response shapes, frontend stable).
     */
    @Transactional
    public void updateLivestream(Long gameId, Map<String, Object> data) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found"));

        if (data.containsKey("streamUrl")) {
            game.setStreamUrl((String) data.get("streamUrl"));
        }
        if (data.containsKey("status")) {
            game.setStatus((String) data.get("status"));
        }
        if (data.containsKey("homeScore")) {
            game.setHomeScore((Integer) data.get("homeScore"));
        }
        if (data.containsKey("awayScore")) {
            game.setAwayScore((Integer) data.get("awayScore"));
        }
        if (data.containsKey("possessionTeamId")) {
            game.setPossessionTeamId(Long.valueOf(data.get("possessionTeamId").toString()));
        }
        if (data.containsKey("currentDown")) {
            game.setCurrentDown((Integer) data.get("currentDown"));
        }
        if (data.containsKey("distance")) {
            game.setDistance((String) data.get("distance"));
        }
        if (data.containsKey("yardLine")) {
            game.setYardLine((String) data.get("yardLine"));
        }

        gameRepository.save(game);
    }

    /**
     * Public scoreboard projection of a single game. Throws 404 when the row
     * is missing (or soft-deleted via {@code @SQLRestriction}). The returned
     * {@link PublicGameResponse} omits PlayerPrivacy-covered fields entirely
     * — it carries no player identifiers — so no {@code PublicDtoFilter}
     * masking call is required at this level.
     */
    @Transactional(readOnly = true)
    public PublicGameResponse getPublicGame(Long id) {
        Game game = gameRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));
        return PublicGameResponse.builder()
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
                .build();
    }
}
