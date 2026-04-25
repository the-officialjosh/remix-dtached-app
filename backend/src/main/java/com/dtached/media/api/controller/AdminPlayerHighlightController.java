package com.dtached.media.api.controller;

import com.dtached.media.api.request.PlayerHighlightRequest;
import com.dtached.media.api.request.PlayerHighlightUpdateRequest;
import com.dtached.media.api.request.ReorderHighlightsRequest;
import com.dtached.media.api.response.PlayerHighlightResponse;
import com.dtached.media.application.service.PlayerHighlightService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin endpoints for managing player highlights. Issue #798 / G.6.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPlayerHighlightController {

    private final PlayerHighlightService service;

    @GetMapping("/players/{playerId}/highlights")
    public List<PlayerHighlightResponse> list(@PathVariable Long playerId) {
        return service.listForPlayer(playerId);
    }

    @PostMapping("/players/{playerId}/highlights")
    public ResponseEntity<PlayerHighlightResponse> create(
            @PathVariable Long playerId,
            @Valid @RequestBody PlayerHighlightRequest request) {
        try {
            PlayerHighlightResponse created = service.tagHighlight(playerId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PutMapping("/highlights/{highlightId}")
    public ResponseEntity<PlayerHighlightResponse> update(
            @PathVariable Long highlightId,
            @Valid @RequestBody PlayerHighlightUpdateRequest request) {
        try {
            return ResponseEntity.ok(service.update(highlightId, request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/highlights/{highlightId}")
    public ResponseEntity<Void> delete(@PathVariable Long highlightId) {
        try {
            service.softDelete(highlightId);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/players/{playerId}/highlights/reorder")
    public ResponseEntity<List<PlayerHighlightResponse>> reorder(
            @PathVariable Long playerId,
            @Valid @RequestBody ReorderHighlightsRequest request) {
        try {
            return ResponseEntity.ok(service.reorder(playerId, request.getHighlightIds()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
