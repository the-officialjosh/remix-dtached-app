package com.dtached.player.api.controller;

import com.dtached.player.api.response.PlayerDTO;
import com.dtached.registration.api.request.PlayerRegistrationRequest;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.player.application.service.PlayerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/players")
@RequiredArgsConstructor
public class PlayerController {

    private final PlayerService playerService;

    /**
     * Register as a player. Optionally include an invite code to join a team.
     * Public endpoint but links to user if authenticated.
     */
    @PostMapping("/register")
    public ResponseEntity<PlayerDTO> registerPlayer(
            Authentication authentication,
            @Valid @RequestBody PlayerRegistrationRequest request
    ) {
        String email = authentication != null ? authentication.getName() : null;
        if (email == null) {
            throw new IllegalStateException("You must be logged in to register as a player");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(playerService.registerPlayer(email, request));
    }

    /**
     * Get current user's player profile.
     */
    @GetMapping("/me")
    public ResponseEntity<PlayerDTO> getMyPlayer(Authentication authentication) {
        return ResponseEntity.ok(playerService.getMyPlayer(authentication.getName()));
    }

    /**
     * Set the player's active card tier (issue #582). Server validates the
     * unlock conditions; this endpoint always acts on the authenticated
     * user's own player record.
     */
    @PatchMapping("/me/active-card-tier")
    @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
    public ResponseEntity<PlayerDTO> updateActiveCardTier(
            Authentication authentication,
            @Valid @RequestBody com.dtached.player.api.request.UpdateActiveCardTierRequest request
    ) {
        return ResponseEntity.ok(
                playerService.updateActiveCardTier(authentication.getName(), request.getTier()));
    }

    /**
     * Get the authenticated player's own team with roster + division data.
     */
    @GetMapping("/my-team")
    public ResponseEntity<TeamDTO> getMyTeam(Authentication authentication) {
        TeamDTO team = playerService.getMyTeam(authentication.getName());
        if (team == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(team);
    }

    /**
     * Look up a player by their unique player tag.
     * Coaches use this to add players to their team.
     */
    @GetMapping("/by-tag/{tag}")
    public ResponseEntity<PlayerDTO> getPlayerByTag(@PathVariable String tag) {
        return ResponseEntity.ok(playerService.getPlayerByTag(tag));
    }

    /**
     * Browse free agents. Optionally filter by position.
     * Pass includeUnverified=true to include unverified free agents.
     */
    @GetMapping("/free-agents")
    public ResponseEntity<List<PlayerSummaryDTO>> getFreeAgents(
            @RequestParam(required = false) String position,
            @RequestParam(required = false, defaultValue = "false") boolean includeUnverified
    ) {
        return ResponseEntity.ok(playerService.getFreeAgents(position, includeUnverified));
    }

    /**
     * Verify a player's identity (admin or self).
     */
    @PostMapping("/verify")
    public ResponseEntity<java.util.Map<String, String>> verifyPlayer(
            Authentication authentication,
            @RequestBody java.util.Map<String, Object> body
    ) {
        Long playerId = body.containsKey("playerId")
                ? Long.valueOf(body.get("playerId").toString())
                : null;
        playerService.verifyPlayer(authentication.getName(), playerId);
        return ResponseEntity.ok(java.util.Map.of("message", "Player verified"));
    }

    /**
     * Toggle free agent market visibility.
     * Only verified players without a team can toggle.
     */
    @PutMapping("/me/free-agent")
    public ResponseEntity<java.util.Map<String, Object>> toggleFreeAgent(Authentication authentication) {
        boolean newState = playerService.toggleFreeAgentVisibility(authentication.getName());
        return ResponseEntity.ok(java.util.Map.of(
                "message", newState ? "Now visible on the market" : "Hidden from the market",
                "openToOffers", newState
        ));
    }

    /**
     * Set free agent visibility for the coach market.
     * Accepts { "visible": true/false }.
     */
    @PutMapping("/me/free-agent-visibility")
    public ResponseEntity<java.util.Map<String, Object>> setFreeAgentVisibility(
            Authentication authentication,
            @RequestBody java.util.Map<String, Boolean> body
    ) {
        Boolean visible = body.get("visible");
        if (visible == null) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", (Object) "Missing 'visible' field"));
        }
        boolean newState = playerService.setFreeAgentVisibility(authentication.getName(), visible);
        return ResponseEntity.ok(java.util.Map.of(
                "message", (Object) (newState ? "Now visible to coaches" : "Hidden from coaches"),
                "freeAgentVisible", (Object) newState
        ));
    }
}
