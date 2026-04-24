package com.dtached.admin.api.controller;

import com.dtached.admin.api.response.AdminGameDetailResponse;
import com.dtached.admin.application.service.AdminGameService;
import com.dtached.auth.application.service.UserService;
import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.GameDTO;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.application.service.GameScoreService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGameController {

    private final AdminGameService adminGameService;
    private final GameScoreService gameScoreService;
    private final UserService userService;

    @GetMapping("/games")
    public ResponseEntity<List<GameDTO>> getAllGames() {
        return ResponseEntity.ok(adminGameService.getAllGames());
    }

    /**
     * Admin detail read for the game detail page (A.7 / #729). Returns the
     * public scoreboard fields plus admin-only metadata (notes, forfeit
     * flags) and an enriched status timeline that carries the acting
     * user's id for audit drill-through.
     */
    @GetMapping("/games/{id}")
    public ResponseEntity<AdminGameDetailResponse> getGameDetail(@PathVariable Long id) {
        return ResponseEntity.ok(adminGameService.getGameDetail(id));
    }

    @PostMapping("/games")
    public ResponseEntity<GameDTO> createGame(@RequestBody GameDTO data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminGameService.createOrUpdateGame(data));
    }

    /**
     * Admin-only score override (A.5 / #727). Bypasses the state-machine
     * guards enforced by {@code POST /api/staff/games/{id}/score} — can
     * write a score onto a CANCELLED/FORFEIT game, or fix a FINAL that was
     * entered wrong. Every call writes a {@code SCORE_OVERRIDE} audit row.
     */
    @PostMapping("/games/{id}/score")
    public ResponseEntity<PublicGameResponse> overrideScore(
            @PathVariable Long id,
            @Valid @RequestBody StaffGameScoreRequest request,
            @RequestParam(defaultValue = "") String reason,
            Authentication authentication) {
        Long userId = userService.findByEmail(authentication.getName()).getId();
        return ResponseEntity.ok(gameScoreService.applyOverride(id, request, userId, reason));
    }
}
