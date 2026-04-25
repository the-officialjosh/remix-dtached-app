package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.application.service.GameService;
import com.dtached.event.application.service.GameUpdateStreamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.ZoneOffset;

/**
 * Public scoreboard read surface. Routes under {@code /api/public/**} are
 * permitted without auth in {@code SecurityConfig} and are governed by
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter} leak rules —
 * never expose PII reachable from here. See plan C.3 / issue #745.
 */
@RestController
@RequestMapping("/api/public/games")
@RequiredArgsConstructor
public class PublicGameController {

    private final GameService gameService;
    private final GameUpdateStreamService streamService;

    /**
     * Public scoreboard read with conditional-GET support (plan C.13 / #819).
     *
     * <p>Returns 200 with full body and a {@code Last-Modified} header derived
     * from {@code game.lastUpdatedAt}. When the client sends
     * {@code If-Modified-Since} and the game has not been written to since
     * that timestamp, returns 304 Not Modified with no body — the live-poll
     * loop in {@code useGamePolling} backs off when it sees a streak of 304s.
     *
     * <p>Granularity is whole seconds: HTTP-date timestamps don't carry
     * sub-second precision, so {@code lastUpdatedAt} is floored before the
     * comparison and exposed in the header. A score write within the same
     * second as the prior poll will still be picked up by the next tick.
     */
    @GetMapping("/{id}")
    public ResponseEntity<PublicGameResponse> getGame(@PathVariable Long id, WebRequest webRequest) {
        PublicGameResponse game = gameService.getPublicGame(id);
        long lastModifiedMillis = game.getLastUpdatedAt() != null
                ? game.getLastUpdatedAt().toEpochSecond(ZoneOffset.UTC) * 1000L
                : -1L;
        // Spring sets the Last-Modified header automatically; if If-Modified-Since
        // matches, it also sets the 304 status — we just bail out with no body.
        if (lastModifiedMillis > 0 && webRequest.checkNotModified(lastModifiedMillis)) {
            return ResponseEntity.status(304).build();
        }
        return ResponseEntity.ok(game);
    }

    /**
     * Server-Sent Events stream of game updates (plan C.14 / #824).
     * Emits a {@code snapshot} event on subscribe and an {@code update}
     * event each time the game is written to. Clients should treat each
     * event payload as the complete public game state.
     */
    @GetMapping(value = "/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamGame(@PathVariable Long id) {
        return streamService.subscribe(id);
    }

}
