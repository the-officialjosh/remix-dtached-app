package com.dtached.event.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.api.response.PublicGameStatusHistoryEntry;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleFieldRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleVenueRef;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.FieldCondition;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.entity.Venue;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GameService {

    private final GameRepository gameRepository;
    private final GameMapper gameMapper;
    private final GameStatusHistoryRepository gameStatusHistoryRepository;
    private final UserRepository userRepository;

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
            // Normalize to canonical GameStatus.name() — V118 CHECK constraint
            // rejects anything outside the enum vocabulary. Lifecycle guards
            // are handled separately by GameStatusTransitionService; this path
            // is the legacy partial-patch contract preserved for #530.
            String raw = (String) data.get("status");
            if (raw != null && !raw.isBlank()) {
                String upper = raw.trim().toUpperCase();
                try {
                    com.dtached.event.domain.enums.GameStatus parsed =
                            com.dtached.event.domain.enums.GameStatus.valueOf(upper);
                    game.setStatus(parsed.name());
                } catch (IllegalArgumentException ex) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Invalid game status: " + raw);
                }
            }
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
                .fieldDetail(projectFieldDetail(game.getFieldEntity()))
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
                .periodFormat(game.getDivision() != null && game.getDivision().getPeriodFormat() != null
                        ? game.getDivision().getPeriodFormat().name() : null)
                .maxPeriods(game.getDivision() != null && game.getDivision().getPeriodFormat() != null
                        ? game.getDivision().getPeriodFormat().getMaxPeriods() : null)
                .periodDurationSeconds(game.getDivision() != null
                        ? game.getDivision().getPeriodDurationSeconds() : null)
                .clockSeconds(game.getClockSeconds())
                .isClockRunning(game.getIsClockRunning())
                .lastScoredAt(game.getLastScoredAt())
                .lastUpdatedAt(game.getLastUpdatedAt())
                .statusHistory(loadPublicStatusHistory(id))
                .build();
    }

    /**
     * Load and map the append-only status audit for a game. Resolves user
     * ids to display names with a single batched {@code findAllById} to
     * avoid N+1 when the same moderator drives many transitions. Returns
     * an empty list when nothing has been recorded.
     */
    @Transactional(readOnly = true)
    public List<PublicGameStatusHistoryEntry> loadPublicStatusHistory(Long gameId) {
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
                        .collect(Collectors.toMap(User::getId, GameService::formatUserName));
        return rows.stream()
                .map(row -> PublicGameStatusHistoryEntry.builder()
                        .id(row.getId())
                        .from(row.getFromStatus())
                        .to(row.getToStatus())
                        .changedAt(row.getCreatedAt())
                        .changedByName(row.getChangedByUserId() != null
                                ? nameById.get(row.getChangedByUserId())
                                : null)
                        .reason(row.getReason())
                        .build())
                .toList();
    }

    /**
     * A.8 follow-up (#918) — project the structured {@link Field}+{@link Venue}
     * summary onto the public game-detail wire. Returns {@code null} for games
     * that only carry the legacy free-form {@code field} string. Mirrors the
     * schedule-response field projector so the two surfaces stay in sync.
     */
    private ScheduleFieldRef projectFieldDetail(Field field) {
        if (field == null) return null;
        FieldCondition condition = field.getFieldCondition();
        return ScheduleFieldRef.builder()
                .id(field.getId())
                .name(field.getName())
                .location(field.getLocation())
                .fieldNumber(field.getFieldNumber())
                .condition(condition != null ? condition.name() : null)
                .weatherTempCelsius(field.getWeatherTempCelsius())
                .weatherHumidityPct(field.getWeatherHumidityPct())
                .lastConditionUpdateAt(field.getLastConditionUpdateAt())
                .venue(projectVenue(field.getVenue()))
                .build();
    }

    private ScheduleVenueRef projectVenue(Venue venue) {
        if (venue == null) return null;
        return ScheduleVenueRef.builder()
                .id(venue.getId())
                .name(venue.getName())
                .location(venue.getLocation())
                .capacity(venue.getCapacity())
                .amenities(venue.getAmenities())
                .build();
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
