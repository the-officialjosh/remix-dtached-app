package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.StaffGameClockRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.enums.ClockAction;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles server-authoritative clock mutations for live games (plan C.4 /
 * #749). Scorers send verbs (START/PAUSE/RESET/SET) to
 * {@code PATCH /api/staff/games/{id}/clock}; the server is the single source
 * of truth for clock state — this prevents client tampering and keeps every
 * viewer in sync.
 *
 * <p>MVP does not advance the clock server-side; {@code clockSeconds} is
 * stored directly and clients reconcile the live delta locally between polls
 * using {@link Game#getClockRunningStartAt()} when {@link Game#getIsClockRunning()}
 * is true. A later enhancement can move elapsed-time derivation server-side.
 *
 * <p>The reuse of {@link GameScoreService#projectPublic(Game)} would be nice
 * but that method is private and the service focus is different; a small
 * duplicate projector here is acceptable per CLAUDE.md's "three lines beats a
 * premature abstraction" rule.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameClockService {

    /**
     * Fallback period duration when the game's division has no configured
     * duration yet. 20 minutes matches the 7v7 flag-football default cited
     * in the plan; plan C.5 (#754) introduces a per-division override that
     * takes precedence when set.
     */
    static final int DEFAULT_PERIOD_DURATION_SECONDS = 1200;

    private final GameRepository gameRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    @Transactional
    public PublicGameResponse updateClock(Long gameId,
                                          StaffGameClockRequest req,
                                          Long userId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));

        Integer previousSeconds = game.getClockSeconds();
        Boolean previousRunning = game.getIsClockRunning();
        LocalDateTime now = LocalDateTime.now();

        switch (req.getAction()) {
            case START -> applyStart(game, now);
            case PAUSE -> applyPause(game, req, now);
            case RESET -> applyReset(game, now);
            case SET -> applySet(game, req, now);
        }

        game.setLastUpdatedAt(now);
        Game saved = gameRepository.save(game);

        eventPublisher.publishEvent(new GameUpdatedEvent(saved.getId(), saved.getLastUpdatedAt()));

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("action", req.getAction().name());
        snapshot.put("previousClockSeconds", previousSeconds);
        snapshot.put("previousIsClockRunning", previousRunning);
        snapshot.put("newClockSeconds", saved.getClockSeconds());
        snapshot.put("newIsClockRunning", saved.getIsClockRunning());
        auditService.logAction(
                "GAME",
                saved.getId(),
                "CLOCK_" + req.getAction().name(),
                userId,
                snapshot,
                "Clock " + req.getAction().name() + " via /api/staff/games/" + saved.getId() + "/clock");

        return projectPublic(saved);
    }

    private void applyStart(Game game, LocalDateTime now) {
        if (Boolean.TRUE.equals(game.getIsClockRunning())) {
            // Idempotent: already running, preserve the original start anchor.
            return;
        }
        if (game.getClockSeconds() == null) {
            game.setClockSeconds(0);
        }
        game.setIsClockRunning(true);
        game.setClockRunningStartAt(now);
    }

    private void applyPause(Game game, StaffGameClockRequest req, LocalDateTime now) {
        if (req.getClockSeconds() != null) {
            game.setClockSeconds(req.getClockSeconds());
        } else if (game.getClockSeconds() == null) {
            game.setClockSeconds(0);
        }
        game.setIsClockRunning(false);
        game.setClockRunningStartAt(null);
    }

    private void applyReset(Game game, LocalDateTime now) {
        int duration = resolvePeriodDurationSeconds(game);
        game.setClockSeconds(duration);
        game.setIsClockRunning(false);
        game.setClockRunningStartAt(null);
    }

    private void applySet(Game game, StaffGameClockRequest req, LocalDateTime now) {
        if (req.getClockSeconds() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "clockSeconds is required for action=SET");
        }
        game.setClockSeconds(req.getClockSeconds());
        // SET preserves the running flag — scorer may tweak the number mid-tick.
        if (Boolean.TRUE.equals(game.getIsClockRunning())) {
            game.setClockRunningStartAt(now);
        }
    }

    /**
     * Per-division period duration (plan C.5 / #754). Falls back to the 7v7
     * default when the game has no division wired up — early fixtures and
     * exhibitions are still allowed to exist without a division row.
     */
    int resolvePeriodDurationSeconds(Game game) {
        if (game.getDivision() != null
                && game.getDivision().getPeriodDurationSeconds() != null
                && game.getDivision().getPeriodDurationSeconds() > 0) {
            return game.getDivision().getPeriodDurationSeconds();
        }
        return DEFAULT_PERIOD_DURATION_SECONDS;
    }

    private PublicGameResponse projectPublic(Game game) {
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
                .build();
    }
}
