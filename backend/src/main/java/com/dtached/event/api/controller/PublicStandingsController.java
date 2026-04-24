package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicStandingsResponseDTO;
import com.dtached.event.application.service.PublicStandingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only standings surface. Routes under {@code /api/public/**}
 * are permitted without auth by {@code SecurityConfig}. Soft-deleted
 * standings rows are filtered out via the entity-level
 * {@code @SQLRestriction("deleted_at IS NULL")}.
 *
 * <p>Issue #748 — Tournament v2 B.5.
 */
@RestController
@RequestMapping("/api/public/standings")
@RequiredArgsConstructor
public class PublicStandingsController {

    private final PublicStandingsService publicStandingsService;

    @GetMapping
    public ResponseEntity<PublicStandingsResponseDTO> getStandings(
            @RequestParam(value = "eventId", required = false) Long eventId) {
        return ResponseEntity.ok(publicStandingsService.getStandings(eventId));
    }
}
