package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.application.service.GameService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

    @GetMapping("/{id}")
    public PublicGameResponse getGame(@PathVariable Long id) {
        return gameService.getPublicGame(id);
    }
}
