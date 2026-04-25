package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.ScoreCorrectionRequest;
import com.dtached.event.api.response.ScoreCorrectionResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GamePlay;
import com.dtached.event.domain.entity.GameScoreCorrection;
import com.dtached.event.domain.enums.PlayType;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GamePlayRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameScoreCorrectionRepository;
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
import java.util.Optional;

/**
 * Applies staff-initiated score corrections (plan C.11 / #805).
 *
 * <p>Write model:
 * <ul>
 *   <li>Append a {@link GameScoreCorrection} row (immutable audit record).</li>
 *   <li>Update the game's current home/away score.</li>
 *   <li>Append a reversal {@link GamePlay} row via {@link PlayByPlayService}
 *       so the play-by-play log still reconstructs the scoreboard when
 *       replayed in order. The reversal carries {@link PlayType#PENALTY}
 *       with a descriptive message — PlayType doesn't need a dedicated
 *       "correction" value since the type table is meant for game actions.</li>
 *   <li>Best-effort audit entry via {@link AuditService}.</li>
 *   <li>Publish {@link GameUpdatedEvent} so the SSE stream picks it up.</li>
 * </ul>
 *
 * <p>Idempotency: each correction requires a client-generated key. A replay
 * with the same (user, key) returns the prior correction unchanged; the
 * unique constraint on the table guarantees we never double-apply even
 * under concurrent retries.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScoreCorrectionService {

    private final GameRepository gameRepository;
    private final GamePlayRepository gamePlayRepository;
    private final GameScoreCorrectionRepository correctionRepository;
    private final UserRepository userRepository;
    private final PlayByPlayService playByPlayService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ScoreCorrectionResponse applyCorrection(Long gameId,
                                                   ScoreCorrectionRequest req,
                                                   Long userId) {
        Optional<GameScoreCorrection> prior = correctionRepository
                .findByCorrectedBy_IdAndIdempotencyKey(userId, req.getIdempotencyKey());
        if (prior.isPresent()) {
            GameScoreCorrection existing = prior.get();
            if (!existing.getGame().getId().equals(gameId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "idempotencyKey already used for a different game");
            }
            log.debug("Idempotent replay of correction {} by user {}",
                    existing.getId(), userId);
            return toResponse(existing, true);
        }

        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));

        GamePlay pinnedPlay = null;
        if (req.getPlayId() != null) {
            pinnedPlay = gamePlayRepository.findById(req.getPlayId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Play not found"));
            if (!pinnedPlay.getGame().getId().equals(gameId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "playId does not belong to this game");
            }
        }

        User corrector = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Integer previousHome = game.getHomeScore() != null ? game.getHomeScore() : 0;
        Integer previousAway = game.getAwayScore() != null ? game.getAwayScore() : 0;

        game.setHomeScore(req.getNewHomeScore());
        game.setAwayScore(req.getNewAwayScore());
        LocalDateTime now = LocalDateTime.now();
        game.setLastUpdatedAt(now);
        if (!previousHome.equals(req.getNewHomeScore())
                || !previousAway.equals(req.getNewAwayScore())) {
            game.setLastScoredAt(now);
        }
        gameRepository.save(game);

        GameScoreCorrection correction = correctionRepository.save(GameScoreCorrection.builder()
                .game(game)
                .play(pinnedPlay)
                .previousHomeScore(previousHome)
                .previousAwayScore(previousAway)
                .newHomeScore(req.getNewHomeScore())
                .newAwayScore(req.getNewAwayScore())
                .reason(req.getReason())
                .correctedBy(corrector)
                .idempotencyKey(req.getIdempotencyKey())
                .build());

        // Reversal play — team attribution is the team on the pinned play
        // when present, else the home team (corrections without a pinned
        // play are ledger-level adjustments, not scoring actions).
        if (pinnedPlay != null && pinnedPlay.getTeam() != null) {
            playByPlayService.recordPlay(
                    game,
                    pinnedPlay.getTeam(),
                    PlayType.PENALTY,
                    "Correction: " + req.getReason(),
                    req.getNewHomeScore(),
                    req.getNewAwayScore(),
                    corrector);
        } else if (game.getHomeTeam() != null) {
            playByPlayService.recordPlay(
                    game,
                    game.getHomeTeam(),
                    PlayType.PENALTY,
                    "Correction: " + req.getReason(),
                    req.getNewHomeScore(),
                    req.getNewAwayScore(),
                    corrector);
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("homeScore", Map.of(
                "from", String.valueOf(previousHome),
                "to", String.valueOf(req.getNewHomeScore())));
        snapshot.put("awayScore", Map.of(
                "from", String.valueOf(previousAway),
                "to", String.valueOf(req.getNewAwayScore())));
        snapshot.put("reason", req.getReason());
        if (pinnedPlay != null) {
            snapshot.put("playId", String.valueOf(pinnedPlay.getId()));
        }
        auditService.logAction(
                "GAME",
                game.getId(),
                "SCORE_CORRECTION",
                userId,
                snapshot,
                "Score correction: " + req.getReason());

        eventPublisher.publishEvent(new GameUpdatedEvent(game.getId(), game.getLastUpdatedAt()));

        return toResponse(correction, false);
    }

    private ScoreCorrectionResponse toResponse(GameScoreCorrection c, boolean replay) {
        return ScoreCorrectionResponse.builder()
                .correctionId(c.getId())
                .gameId(c.getGame().getId())
                .playId(c.getPlay() != null ? c.getPlay().getId() : null)
                .previousHomeScore(c.getPreviousHomeScore())
                .previousAwayScore(c.getPreviousAwayScore())
                .newHomeScore(c.getNewHomeScore())
                .newAwayScore(c.getNewAwayScore())
                .reason(c.getReason())
                .correctedByUserId(c.getCorrectedBy().getId())
                .correctedAt(c.getCreatedAt())
                .idempotentReplay(replay)
                .build();
    }
}
