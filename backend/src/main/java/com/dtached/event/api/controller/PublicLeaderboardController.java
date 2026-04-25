package com.dtached.event.api.controller;

import com.dtached.event.api.response.LeaderboardEntryDTO;
import com.dtached.event.application.service.LeaderboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Public single-stat leaderboard endpoint
 * {@code GET /api/public/events/{id}/leaders?stat=&type=&limit=} (E.4 / #758).
 *
 * <p>Complements the existing {@code /stat-leaders} module endpoint (E.8 /
 * #781) which returns ALL stats; this one is filterable to a single stat
 * code and switches between PLAYER / TEAM aggregation. No authentication —
 * leaderboards are public.
 *
 * <p>Sets a 5-minute {@code Cache-Control} header per spec; clients and
 * upstream caches may safely reuse the response.
 *
 * <p>References issue #758 — Tournament v2 E.4.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class PublicLeaderboardController {

    private final LeaderboardService leaderboardService;

    @GetMapping("/{eventId:\\d+}/leaders")
    public ResponseEntity<List<LeaderboardEntryDTO>> leaders(
            @PathVariable Long eventId,
            @RequestParam("stat") String statCode,
            @RequestParam(value = "type", defaultValue = "PLAYER") String type,
            @RequestParam(value = "limit", defaultValue = "10") int limit) {
        LeaderboardService.Subject subject;
        try {
            subject = LeaderboardService.Subject.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        }
        List<LeaderboardEntryDTO> body = leaderboardService.leaders(eventId, statCode, subject, limit);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePublic())
                .body(body);
    }
}
