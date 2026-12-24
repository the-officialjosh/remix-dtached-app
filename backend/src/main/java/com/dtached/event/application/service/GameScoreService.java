package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.entity.StaffScoreIdempotency;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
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
import java.util.LinkedHashMap;
import java.util.Map;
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
 *
 * <p>Admin override (A.5 / #727) bypasses the state machine entirely via
 * {@link #applyOverride}, for correcting mis-entered finals or scoring a
 * CANCELLED game. Every mutation — staff and admin — writes a best-effort
 * row to {@code audit_log} via {@link AuditService}.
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
    private final GameStatusHistoryRepository gameStatusHistoryRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;
    private final StandingsService standingsService;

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

        Integer previousHomeScore = game.getHomeScore();
        Integer previousAwayScore = game.getAwayScore();

        if (req.getPeriod() != null) {
            validatePeriodForDivision(game, req.getPeriod());
        }
        if (req.getPossessionTeamId() != null) {
            validatePossessionForGame(game, req.getPossessionTeamId());
        }

        boolean scoreChanged = !req.getHomeScore().equals(game.getHomeScore())
                || !req.getAwayScore().equals(game.getAwayScore());
        String previousStatus = game.getStatus();

        game.setHomeScore(req.getHomeScore());
        game.setAwayScore(req.getAwayScore());
        if (req.getPeriod() != null) game.setPeriod(req.getPeriod());
        if (req.getClockSeconds() != null) game.setClockSeconds(req.getClockSeconds());
        if (req.getPossessionTeamId() != null) game.setPossessionTeamId(req.getPossessionTeamId());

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

        // A transition to FINAL already updates standings. A correction to a
        // finished game has no transition, even if the form resends its status.
        if (scoreChanged && (req.getStatus() == null || req.getStatus().equalsIgnoreCase(previousStatus))) {
            recomputeIfCompleted(saved);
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

        // Best-effort audit trail (A.5 / #727). `AuditService.logAction` swallows
        // DataAccessException internally, so an audit_log failure can never roll
        // back this transaction — no try/catch needed at the call site.
        Map<String, Object> snapshot = buildScoreSnapshot(
                previousHomeScore, previousAwayScore, saved, null);
        auditService.logAction(
                "GAME",
                saved.getId(),
                "SCORE_ENTERED",
                userId,
                snapshot,
                "Staff score update via /api/staff/games/" + saved.getId() + "/score");

        return projectPublic(saved);
    }

    /**
     * Admin-only override that bypasses the state-machine guards (A.5 / #727).
     * Used to correct a finalised-but-wrong score, or to score a game that was
     * flipped to CANCELLED/FORFEIT by mistake. Does NOT use the idempotency
     * table — an admin owns the write and must mean it.
     *
     * <p>Status changes skip {@link GameStatusTransitionService#transitionTo}
     * and are applied directly, with a {@link GameStatusHistory} row appended
     * so the audit trail still captures from/to. Every call writes a
     * {@code SCORE_OVERRIDE} audit entry via {@link AuditService} (best-effort).
     */
    @Transactional
    public PublicGameResponse applyOverride(Long gameId,
                                            StaffGameScoreRequest req,
                                            Long adminUserId,
                                            String reason) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));

        Integer previousHomeScore = game.getHomeScore();
        Integer previousAwayScore = game.getAwayScore();
        String previousStatus = game.getStatus();

        boolean scoreChanged = !req.getHomeScore().equals(game.getHomeScore())
                || !req.getAwayScore().equals(game.getAwayScore());

        game.setHomeScore(req.getHomeScore());
        game.setAwayScore(req.getAwayScore());
        if (req.getPeriod() != null) game.setPeriod(req.getPeriod());
        if (req.getClockSeconds() != null) game.setClockSeconds(req.getClockSeconds());
        if (req.getPossessionTeamId() != null) game.setPossessionTeamId(req.getPossessionTeamId());

        LocalDateTime now = LocalDateTime.now();
        game.setLastUpdatedAt(now);
        if (scoreChanged) {
            game.setLastScoredAt(now);
        }

        // Bypass state machine — admin override is the escape hatch for when
        // the guards say "no" but reality disagrees (e.g. scoring a CANCELLED game).
        boolean statusChanged = req.getStatus() != null
                && !req.getStatus().equals(previousStatus);
        if (statusChanged) {
            game.setStatus(req.getStatus());
        }

        Game saved = gameRepository.save(game);

        if (statusChanged) {
            String normalizedReason = (reason == null || reason.isBlank()) ? null : reason;
            gameStatusHistoryRepository.save(GameStatusHistory.builder()
                    .game(saved)
                    .fromStatus(previousStatus)
                    .toStatus(req.getStatus())
                    .changedByUserId(adminUserId)
                    .reason(normalizedReason)
                    .build());
        }

        eventPublisher.publishEvent(new GameUpdatedEvent(saved.getId(), saved.getLastUpdatedAt()));

        // Admin override sets status directly (bypassing the transition service that
        // normally recomputes standings), so recompute here when the game is
        // standings-relevant — otherwise an admin-entered final score never reaches
        // the standings (#974).
        recomputeIfCompleted(saved);

        // Best-effort audit (swallows persistence errors, see AuditService).
        Map<String, Object> snapshot = buildScoreSnapshot(
                previousHomeScore, previousAwayScore, saved, previousStatus);
        snapshot.put("reason", reason == null ? "" : reason);
        auditService.logAction(
                "GAME",
                saved.getId(),
                "SCORE_OVERRIDE",
                adminUserId,
                snapshot,
                "Admin override: " + (reason == null || reason.isBlank() ? "no reason" : reason));

        return projectPublic(saved);
    }

    private void recomputeIfCompleted(Game game) {
        if (game.getEvent() != null && ("FINAL".equalsIgnoreCase(game.getStatus())
                || "FORFEIT".equalsIgnoreCase(game.getStatus()))) {
            standingsService.recomputeForEvent(game.getEvent().getId());
        }
    }

    /**
     * Reject periods beyond the division's format max (plan C.5 / #754).
     * Admin override is the escape hatch — this runs only on the scorer
     * path where we want hard guards.
     */
    private void validatePeriodForDivision(Game game, int period) {
        if (game.getDivision() == null || game.getDivision().getPeriodFormat() == null) {
            return;
        }
        int max = game.getDivision().getPeriodFormat().getMaxPeriods();
        if (period > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "period " + period + " exceeds max " + max
                            + " for format " + game.getDivision().getPeriodFormat().name());
        }
    }

    /**
     * Reject possession toggles that don't match either participating team
     * (plan C.6 / #762). Scorers shouldn't be able to assign the ball to a
     * team that isn't on the field.
     */
    private void validatePossessionForGame(Game game, long possessionTeamId) {
        Long home = game.getHomeTeam() != null ? game.getHomeTeam().getId() : null;
        Long away = game.getAwayTeam() != null ? game.getAwayTeam().getId() : null;
        if (!Long.valueOf(possessionTeamId).equals(home)
                && !Long.valueOf(possessionTeamId).equals(away)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "possessionTeamId " + possessionTeamId
                            + " is not a participant in this game");
        }
    }

    private Map<String, Object> buildScoreSnapshot(Integer previousHomeScore,
                                                   Integer previousAwayScore,
                                                   Game saved,
                                                   String previousStatus) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("homeScore", Map.of(
                "from", String.valueOf(previousHomeScore),
                "to", String.valueOf(saved.getHomeScore())));
        snapshot.put("awayScore", Map.of(
                "from", String.valueOf(previousAwayScore),
                "to", String.valueOf(saved.getAwayScore())));
        if (previousStatus != null) {
            snapshot.put("status", Map.of(
                    "from", String.valueOf(previousStatus),
                    "to", String.valueOf(saved.getStatus())));
        } else {
            snapshot.put("status", String.valueOf(saved.getStatus()));
        }
        snapshot.put("period", String.valueOf(saved.getPeriod()));
        snapshot.put("clockSeconds", String.valueOf(saved.getClockSeconds()));
        snapshot.put("possessionTeamId", String.valueOf(saved.getPossessionTeamId()));
        return snapshot;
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
                String.valueOf(req.getPossessionTeamId()),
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
