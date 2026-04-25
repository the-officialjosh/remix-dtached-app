package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicStandingsResponseDTO;
import com.dtached.event.application.service.PublicStandingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only standings surface. Routes under {@code /api/public/**}
 * are permitted without auth by {@code SecurityConfig}. Soft-deleted
 * standings rows are filtered out via the entity-level
 * {@code @SQLRestriction("deleted_at IS NULL")}.
 *
 * <p>Issue #748 — Tournament v2 B.5, issue #738 — Tournament v2 B.2.
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicStandingsController {

    private final PublicStandingsService publicStandingsService;

    @GetMapping("/standings")
    public ResponseEntity<PublicStandingsResponseDTO> getStandings(
            @RequestParam(value = "eventId", required = false) Long eventId) {
        return ResponseEntity.ok(publicStandingsService.getStandings(eventId));
    }

    /**
     * Event-scoped alias required by the B.2 (#738) contract:
     * {@code GET /api/public/events/{eventId}/standings}. Resolves to the same
     * grouped-by-division payload as {@link #getStandings(Long)}.
     */
    @GetMapping("/events/{eventId}/standings")
    public ResponseEntity<PublicStandingsResponseDTO> getStandingsForEvent(
            @PathVariable Long eventId) {
        return ResponseEntity.ok(publicStandingsService.getStandings(eventId));
    }
}
