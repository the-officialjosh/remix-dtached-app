package com.dtached.event.application.service;

import com.dtached.event.application.event.GameFinalizedEvent;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.event.domain.exception.InvalidStateTransitionException;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class GameStatusTransitionService {

    private static final Map<GameStatus, Set<GameStatus>> ALLOWED_TRANSITIONS;

    static {
        ALLOWED_TRANSITIONS = new EnumMap<>(GameStatus.class);
        ALLOWED_TRANSITIONS.put(GameStatus.SCHEDULED,
                EnumSet.of(GameStatus.LIVE, GameStatus.POSTPONED, GameStatus.CANCELLED,
                        GameStatus.FORFEIT, GameStatus.NO_CONTEST));
        ALLOWED_TRANSITIONS.put(GameStatus.LIVE,
                EnumSet.of(GameStatus.HALFTIME, GameStatus.FINAL, GameStatus.POSTPONED,
                        GameStatus.CANCELLED, GameStatus.FORFEIT, GameStatus.NO_CONTEST));
        ALLOWED_TRANSITIONS.put(GameStatus.HALFTIME,
                EnumSet.of(GameStatus.LIVE, GameStatus.FINAL, GameStatus.POSTPONED,
                        GameStatus.CANCELLED, GameStatus.FORFEIT, GameStatus.NO_CONTEST));
        ALLOWED_TRANSITIONS.put(GameStatus.FINAL, EnumSet.noneOf(GameStatus.class));
        ALLOWED_TRANSITIONS.put(GameStatus.POSTPONED,
                EnumSet.of(GameStatus.SCHEDULED, GameStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(GameStatus.CANCELLED, EnumSet.noneOf(GameStatus.class));
        ALLOWED_TRANSITIONS.put(GameStatus.FORFEIT, EnumSet.noneOf(GameStatus.class));
        ALLOWED_TRANSITIONS.put(GameStatus.NO_CONTEST, EnumSet.noneOf(GameStatus.class));
    }

    private static final Set<GameStatus> STANDINGS_TRIGGER_STATUSES =
            Set.of(GameStatus.FINAL, GameStatus.FORFEIT);

    private final GameRepository gameRepository;
    private final GameStatusHistoryRepository gameStatusHistoryRepository;
    private final StandingsService standingsService;
    private final ApplicationEventPublisher eventPublisher;

    public boolean canTransition(GameStatus from, GameStatus to) {
        Set<GameStatus> allowed = ALLOWED_TRANSITIONS.get(from);
        return allowed != null && allowed.contains(to);
    }

    public void validateTransition(GameStatus from, GameStatus to) {
        if (!canTransition(from, to)) {
            throw new InvalidStateTransitionException(from, to, "transition not permitted by state machine");
        }
    }

    @Transactional
    public Game transitionTo(Game game, GameStatus newStatus, Long changedByUserId, String reason) {
        GameStatus currentStatus = parseStatus(game.getStatus());

        if (currentStatus == newStatus) {
            log.debug("Game {} is already in status {}; no-op", game.getId(), newStatus);
            return game;
        }

        validateTransition(currentStatus, newStatus);

        String fromStatusName = currentStatus.name();
        game.setStatus(newStatus.name());
        game.setLastUpdatedAt(LocalDateTime.now());

        Game saved = gameRepository.save(game);

        GameStatusHistory history = GameStatusHistory.builder()
                .game(saved)
                .fromStatus(fromStatusName)
                .toStatus(newStatus.name())
                .changedByUserId(changedByUserId)
                .reason(reason)
                .build();
        gameStatusHistoryRepository.save(history);

        log.info("Game {} transitioned from {} to {} by user {}", saved.getId(),
                fromStatusName, newStatus.name(), changedByUserId);

        // Trigger standings recompute after terminal result statuses.
        // Wrapped in try/catch per CLAUDE.md best-effort observability pattern —
        // standings failures must never roll back the game-finalization transaction.
        if (STANDINGS_TRIGGER_STATUSES.contains(newStatus) && saved.getEvent() != null) {
            try {
                standingsService.recomputeForEvent(saved.getEvent().getId());
            } catch (Exception ex) {
                log.warn("Standings recompute failed for event {} after game {} transitioned to {} — standings may be stale",
                        saved.getEvent().getId(), saved.getId(), newStatus.name(), ex);
            }

            // Publish a domain event so bracket-advancement (B.13) and other
            // cross-module listeners can react without being wired into this
            // state machine directly. Listener failures are isolated by the
            // listener itself; publish is a best-effort observability signal.
            try {
                Long eventId = saved.getEvent().getId();
                eventPublisher.publishEvent(
                        new GameFinalizedEvent(saved.getId(), eventId, newStatus.name()));
            } catch (Exception ex) {
                log.warn("Failed to publish GameFinalizedEvent for game {} ({} → {})",
                        saved.getId(), fromStatusName, newStatus.name(), ex);
            }
        }

        return saved;
    }

    private GameStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return GameStatus.SCHEDULED;
        }
        try {
            return GameStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown game status '{}'; defaulting to SCHEDULED", status);
            return GameStatus.SCHEDULED;
        }
    }
}
