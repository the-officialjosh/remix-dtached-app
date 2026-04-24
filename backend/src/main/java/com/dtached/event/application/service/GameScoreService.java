package com.dtached.event.application.service;

import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StaffScoreIdempotency;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StaffScoreIdempotencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Applies live-scoring writes from the staff portal (plan C.2 / #739).
 *
 * <p>Idempotency contract, when a caller sends {@code Idempotency-Key}:
 * <ul>
 *   <li>First request with that (user, key): apply, store hash, return new state.</li>
 *   <li>Replay with same (user, key) AND matching body hash: return the
 *       <em>current</em> game state without re-applying.</li>
 *   <li>Replay with same (user, key) but a different hash: 409 Conflict —
 *       the caller used the same key for two different writes, which is
 *       always a client bug and must not silently overwrite.</li>
 * </ul>
 * Without the header, writes apply normally with no dedup record.
 *
 * <p>Status transitions are delegated to {@link GameStatusTransitionService}
 * so the state machine (A.6) is the single source of truth for what's
 * legal — notably LIVE → FINAL, which also triggers standings recompute.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameScoreService {

    /** Replay window — staff score POSTs are never re-tried days later. */
    private static final long IDEMPOTENCY_TTL_HOURS = 24;

    private final GameRepository gameRepository;
    private final StaffScoreIdempotencyRepository idempotencyRepository;
    private final GameStatusTransitionService transitionService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public PublicGameResponse applyScore(Long gameId,
                                         StaffGameScoreRequest req,
                                         Long userId,
                                         String idempotencyKey) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));

        String requestHash = hashRequest(gameId, req);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<StaffScoreIdempotency> existing = idempotencyRepository.findById(
                    new StaffScoreIdempotency.Key(userId, idempotencyKey));
            if (existing.isPresent()) {
                StaffScoreIdempotency rec = existing.get();
                if (!rec.getRequestHash().equals(requestHash)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Idempotency-Key already used with a different request body");
                }
                log.debug("Idempotent replay for game {} by user {}; returning current state",
                        gameId, userId);
                return projectPublic(game);
            }
        }

        boolean scoreChanged = !req.getHomeScore().equals(game.getHomeScore())
                || !req.getAwayScore().equals(game.getAwayScore());

        game.setHomeScore(req.getHomeScore());
        game.setAwayScore(req.getAwayScore());
        if (req.getPeriod() != null) game.setPeriod(req.getPeriod());
        if (req.getClockSeconds() != null) game.setClockSeconds(req.getClockSeconds());

        LocalDateTime now = LocalDateTime.now();
        game.setLastUpdatedAt(now);
        if (scoreChanged) {
            game.setLastScoredAt(now);
        }
        Game saved = gameRepository.save(game);

        if (req.getStatus() != null) {
            GameStatus target = GameStatus.valueOf(req.getStatus());
            saved = transitionService.transitionTo(saved, target, userId, req.getReason());
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            idempotencyRepository.save(StaffScoreIdempotency.builder()
                    .userId(userId)
                    .key(idempotencyKey)
                    .gameId(gameId)
                    .requestHash(requestHash)
                    .createdAt(now)
                    .expiresAt(now.plusHours(IDEMPOTENCY_TTL_HOURS))
                    .build());
        }

        eventPublisher.publishEvent(new GameUpdatedEvent(saved.getId(), saved.getLastUpdatedAt()));

        return projectPublic(saved);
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
                .clockSeconds(game.getClockSeconds())
                .lastScoredAt(game.getLastScoredAt())
                .lastUpdatedAt(game.getLastUpdatedAt())
                .build();
    }

    private String hashRequest(Long gameId, StaffGameScoreRequest req) {
        // Canonical form: pipe-joined fields in a stable order. Avoids JSON
        // serialization surprises (field ordering, null-omission) while
        // staying deterministic across JVMs.
        String canonical = String.join("|",
                String.valueOf(gameId),
                String.valueOf(req.getHomeScore()),
                String.valueOf(req.getAwayScore()),
                String.valueOf(req.getPeriod()),
                String.valueOf(req.getClockSeconds()),
                String.valueOf(req.getStatus()),
                String.valueOf(req.getReason()));
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
