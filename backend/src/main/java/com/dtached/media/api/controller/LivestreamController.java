package com.dtached.media.api.controller;

import com.dtached.media.api.response.LivestreamResponse;
import com.dtached.media.application.service.LivestreamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public (unauthenticated) read endpoints for livestreams — paired with the
 * SecurityConfig permitAll rule on {@code /api/livestreams/**}.
 */
@RestController
@RequestMapping("/api/livestreams")
@RequiredArgsConstructor
public class LivestreamController {

    private final LivestreamService livestreamService;

    @GetMapping("/live")
    public ResponseEntity<List<LivestreamResponse>> live() {
        return ResponseEntity.ok(livestreamService.findLiveNow());
    }

    @GetMapping("/game/{gameId}")
    public ResponseEntity<List<LivestreamResponse>> byGame(@PathVariable Long gameId) {
        return ResponseEntity.ok(livestreamService.findByGame(gameId));
    }

    @GetMapping("/event/{eventId}")
    public ResponseEntity<List<LivestreamResponse>> byEvent(@PathVariable Long eventId) {
        return ResponseEntity.ok(livestreamService.findByEvent(eventId));
    }
}
