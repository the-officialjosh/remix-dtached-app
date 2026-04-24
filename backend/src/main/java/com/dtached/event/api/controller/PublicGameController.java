package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.application.service.GameService;
import com.dtached.event.application.service.GameUpdateStreamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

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

    @GetMapping("/{id}")
    public PublicGameResponse getGame(@PathVariable Long id) {
        return gameService.getPublicGame(id);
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
