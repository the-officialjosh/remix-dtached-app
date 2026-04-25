package com.dtached.admin.application.service;


import com.dtached.admin.api.request.AdminGamePatchRequest;
import com.dtached.admin.api.response.AdminGameDetailResponse;
import com.dtached.admin.api.response.AdminGameStatusHistoryEntry;
import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.application.service.ScheduleConflictService;
import com.dtached.event.application.service.ScheduleConflictService.ScheduleConflict;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.FieldRepository;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
    private final FieldRepository fieldRepository;
    private final ScheduleConflictService scheduleConflictService;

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
        if (data.getStatus() != null) {
            // Normalize to canonical GameStatus.name() form so the V118 CHECK
            // constraint accepts the row. Admin create/update does NOT go through
            // the transition state machine — that's the explicit
            // GameScoreService override path. Unknown values are rejected up
            // front rather than silently coerced.
            String upper = data.getStatus().trim().toUpperCase();
            try {
                com.dtached.event.domain.enums.GameStatus parsed =
                        com.dtached.event.domain.enums.GameStatus.valueOf(upper);
                game.setStatus(parsed.name());
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Invalid game status: " + data.getStatus());
            }
        }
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
        return toDetailResponse(game);
    }

    /**
     * Admin partial update for labels, numbers, notes, and reschedule fields
     * (A.9 / #731). Any combination of present fields is applied; missing
     * keys leave the value untouched. Two safety checks run before save:
     * <ul>
     *   <li>If {@code startTime} or {@code fieldId} changes, we scan
     *       non-terminal games on the target field via
     *       {@link ScheduleConflictService#findConflictsForCandidate} using
     *       the 60-minute {@code DEFAULT_GAME_DURATION_MINUTES} convention
     *       and return 409 on overlap.</li>
     *   <li>If {@code (roundLabel, gameNumber)} change, we probe
     *       {@link GameRepository#findByEventIdAndRoundLabelAndGameNumber}
     *       and return 409 on collision. The Flyway partial unique index
     *       {@code ux_games_event_round_number} is the DB backstop.</li>
     * </ul>
     * Writes a best-effort {@code GAME_PATCHED} audit row whose snapshot
     * captures the previous values of any field that actually changed.
     */
    @Transactional
    public AdminGameDetailResponse patchGame(Long gameId, AdminGamePatchRequest req, Long userId) {
        if (req == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));

        // Snapshot previous values — captured ONLY for fields we actually touch below
        // so the audit payload stays small and meaningful.
        Map<String, Object> previous = new LinkedHashMap<>();

        // ── roundLabel: "" clears, null leaves unchanged ──
        String incomingRoundLabel = req.getRoundLabel();
        boolean roundLabelChanging = false;
        String nextRoundLabel = game.getRoundLabel();
        if (incomingRoundLabel != null) {
            String normalised = incomingRoundLabel.isEmpty() ? null : incomingRoundLabel.trim();
            if (!Objects.equals(normalised, game.getRoundLabel())) {
                roundLabelChanging = true;
                previous.put("roundLabel", game.getRoundLabel());
                nextRoundLabel = normalised;
            }
        }

        // ── gameNumber: null = leave unchanged (no clear path) ──
        Integer incomingGameNumber = req.getGameNumber();
        boolean gameNumberChanging = false;
        Integer nextGameNumber = game.getGameNumber();
        if (incomingGameNumber != null && !Objects.equals(incomingGameNumber, game.getGameNumber())) {
            gameNumberChanging = true;
            previous.put("gameNumber", game.getGameNumber());
            nextGameNumber = incomingGameNumber;
        }

        // ── notes: "" clears, null leaves unchanged ──
        String incomingNotes = req.getNotes();
        if (incomingNotes != null) {
            String normalisedNotes = incomingNotes.isEmpty() ? null : incomingNotes;
            if (!Objects.equals(normalisedNotes, game.getNotes())) {
                previous.put("notes", game.getNotes());
                game.setNotes(normalisedNotes);
            }
        }

        // ── startTime / fieldId: both may trigger a conflict check ──
        LocalDateTime incomingStart = req.getStartTime();
        Long incomingFieldId = req.getFieldId();
        boolean startChanging = incomingStart != null
                && !Objects.equals(incomingStart, game.getStartTime());
        boolean fieldChanging = incomingFieldId != null
                && (game.getFieldEntity() == null
                        || !Objects.equals(incomingFieldId, game.getFieldEntity().getId()));

        if (startChanging || fieldChanging) {
            LocalDateTime effectiveStart = incomingStart != null ? incomingStart : game.getStartTime();
            Long effectiveFieldId = incomingFieldId != null
                    ? incomingFieldId
                    : (game.getFieldEntity() != null ? game.getFieldEntity().getId() : null);
            TournamentEvent event = game.getEvent();
            Long eventId = event != null ? event.getId() : null;

            if (effectiveStart != null && effectiveFieldId != null && eventId != null) {
                List<ScheduleConflict> conflicts = scheduleConflictService.findConflictsForCandidate(
                        eventId,
                        effectiveFieldId,
                        effectiveStart,
                        ScheduleConflictService.DEFAULT_GAME_DURATION_MINUTES,
                        gameId);
                if (!conflicts.isEmpty()) {
                    ScheduleConflict first = conflicts.get(0);
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Schedule conflict: overlap with game #" + first.gameBId()
                                    + " on field #" + first.fieldId());
                }
            }

            if (startChanging) {
                previous.put("startTime", game.getStartTime());
                game.setStartTime(incomingStart);
            }
            if (fieldChanging) {
                Field field = fieldRepository.findById(incomingFieldId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Field #" + incomingFieldId + " does not exist"));
                previous.put("fieldId",
                        game.getFieldEntity() != null ? game.getFieldEntity().getId() : null);
                game.setFieldEntity(field);
                // Keep the free-text mirror in sync so legacy readers (GameDTO / SchedulePage)
                // continue to show the correct field name until they migrate to fieldEntity.
                if (field.getName() != null) {
                    game.setField(field.getName());
                }
            }
        }

        // ── Uniqueness probe for (event, roundLabel, gameNumber) ──
        if (roundLabelChanging || gameNumberChanging) {
            if (roundLabelChanging) {
                game.setRoundLabel(nextRoundLabel);
            }
            if (gameNumberChanging) {
                game.setGameNumber(nextGameNumber);
            }
            TournamentEvent event = game.getEvent();
            if (event != null && game.getRoundLabel() != null && game.getGameNumber() != null) {
                Optional<Game> collision = gameRepository
                        .findByEventIdAndRoundLabelAndGameNumber(
                                event.getId(), game.getRoundLabel(), game.getGameNumber());
                if (collision.isPresent() && !Objects.equals(collision.get().getId(), gameId)) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Round label + game number already used in this event");
                }
            }
        }

        Game saved = gameRepository.save(game);
        auditService.logAction(
                "GAME",
                saved.getId(),
                "GAME_PATCHED",
                userId,
                previous.isEmpty() ? null : previous,
                "Admin patched game via PATCH /api/admin/games/" + gameId);
        return toDetailResponse(saved);
    }

    private AdminGameDetailResponse toDetailResponse(Game game) {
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
                .statusHistory(loadAdminStatusHistory(game.getId()))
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
