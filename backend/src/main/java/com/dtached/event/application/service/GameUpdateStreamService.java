package com.dtached.event.application.service;

import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.event.GameUpdatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Fan-out hub for {@link GameUpdatedEvent} (plan C.14 / #824).
 *
 * <p>Each {@code /api/public/games/{id}/stream} subscriber gets an
 * {@link SseEmitter} that stays open for the game's lifetime (or until the
 * client disconnects). Emitters are indexed by {@code gameId} so publish
 * amortises to O(subscribers-for-that-game), not O(all-subscribers).
 *
 * <p>Cleanup is driven by the emitter callbacks: {@code onCompletion},
 * {@code onTimeout}, and {@code onError} all de-register so a dropped
 * client can't leak past its session. Individual send failures also
 * de-register that emitter but don't prevent fan-out to the rest.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GameUpdateStreamService {

    /** 30-minute ceiling; Spring will emit a timeout event which we use to cleanup. */
    static final long STREAM_TIMEOUT_MILLIS = 30L * 60L * 1000L;

    private final GameService gameService;

    private final Map<Long, List<SseEmitter>> emittersByGame = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long gameId) {
        // Touch the game so 404 surfaces before we hand out an emitter.
        PublicGameResponse initial = gameService.getPublicGame(gameId);

        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MILLIS);
        emittersByGame.computeIfAbsent(gameId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remove(gameId, emitter));
        emitter.onTimeout(() -> remove(gameId, emitter));
        emitter.onError(err -> remove(gameId, emitter));

        try {
            emitter.send(SseEmitter.event().name("snapshot").data(initial));
        } catch (IOException e) {
            log.debug("Initial snapshot failed for game {}: {}", gameId, e.getMessage());
            remove(gameId, emitter);
            emitter.completeWithError(e);
        }
        return emitter;
    }

    /**
     * Fires from the Spring event bus after any write path publishes a
     * {@link GameUpdatedEvent}. Runs async so a slow/broken emitter can't
     * stall the write transaction that triggered the event.
     */
    @Async
    @EventListener
    public void onGameUpdated(GameUpdatedEvent event) {
        List<SseEmitter> subscribers = emittersByGame.get(event.gameId());
        if (subscribers == null || subscribers.isEmpty()) return;

        PublicGameResponse payload;
        try {
            payload = gameService.getPublicGame(event.gameId());
        } catch (RuntimeException e) {
            log.warn("Could not load game {} for SSE fan-out: {}", event.gameId(), e.getMessage());
            return;
        }

        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name("update").data(payload));
            } catch (IOException | IllegalStateException e) {
                log.debug("Dropping emitter for game {}: {}", event.gameId(), e.getMessage());
                remove(event.gameId(), emitter);
                emitter.completeWithError(e);
            }
        }
    }

    int subscriberCount(Long gameId) {
        List<SseEmitter> list = emittersByGame.get(gameId);
        return list == null ? 0 : list.size();
    }

    private void remove(Long gameId, SseEmitter emitter) {
        List<SseEmitter> list = emittersByGame.get(gameId);
        if (list == null) return;
        list.remove(emitter);
        if (list.isEmpty()) emittersByGame.remove(gameId, list);
    }
}
