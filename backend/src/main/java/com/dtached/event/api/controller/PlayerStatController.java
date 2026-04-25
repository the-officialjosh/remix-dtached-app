package com.dtached.event.api.controller;

import com.dtached.event.api.request.RecordPlayerStatRequest;
import com.dtached.event.api.request.UpdatePlayerStatRequest;
import com.dtached.event.api.response.PlayerGameStatDTO;
import com.dtached.event.application.service.PlayerStatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST surface for {@link com.dtached.event.domain.entity.PlayerGameStat}.
 *
 * <p>Reads are open to any authenticated user — individual stat rows on
 * a public game carry no privacy weight. Writes are gated: the caller must be
 * a global ADMIN / STAFF, or hold an active per-event SCORER scope
 * (V84 {@code user_event_scopes}). {@link PlayerStatService} enforces the
 * scope check; the coarse {@code @PreAuthorize} here keeps unauthenticated
 * traffic out entirely.
 *
 * <p>References issue #746 — Tournament v2 E.2.
 */
@Slf4j
@RestController
@RequestMapping("/api/games/{gameId}/stats")
@RequiredArgsConstructor
public class PlayerStatController {

    private final PlayerStatService statService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<PlayerGameStatDTO>> list(@PathVariable Long gameId) {
        return ResponseEntity.ok(statService.listByGame(gameId));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF') or isAuthenticated()")
    public ResponseEntity<PlayerGameStatDTO> record(
            @PathVariable Long gameId,
            @Valid @RequestBody RecordPlayerStatRequest request,
            Authentication authentication) {
        PlayerGameStatDTO result = statService.record(gameId, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PutMapping("/{statId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF') or isAuthenticated()")
    public ResponseEntity<PlayerGameStatDTO> update(
            @PathVariable Long gameId,
            @PathVariable Long statId,
            @Valid @RequestBody UpdatePlayerStatRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(statService.update(gameId, statId, request, authentication.getName()));
    }

    @DeleteMapping("/{statId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF') or isAuthenticated()")
    public ResponseEntity<Void> delete(
            @PathVariable Long gameId,
            @PathVariable Long statId,
            Authentication authentication) {
        statService.softDelete(statId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
