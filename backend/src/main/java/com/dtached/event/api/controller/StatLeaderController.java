package com.dtached.event.api.controller;

import com.dtached.event.api.response.StatLeadersDTO;
import com.dtached.event.application.service.StatLeaderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public stat leaderboards for an event, consumed by the event page's stat
 * leaders module. No authentication required — published events are public.
 *
 * <p>References issue #781 — Tournament v2 E.8.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class StatLeaderController {

    private final StatLeaderService statLeaderService;

    @GetMapping("/{eventId:\\d+}/stat-leaders")
    public ResponseEntity<List<StatLeadersDTO>> byId(@PathVariable Long eventId) {
        return ResponseEntity.ok(statLeaderService.leadersByEventId(eventId));
    }

    @GetMapping("/slug/{slug}/stat-leaders")
    public ResponseEntity<List<StatLeadersDTO>> bySlug(@PathVariable String slug) {
        return ResponseEntity.ok(statLeaderService.leadersByEventSlug(slug));
    }
}
