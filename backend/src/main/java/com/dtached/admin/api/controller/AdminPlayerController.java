package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.AdminPlayerUpsertRequest;
import com.dtached.admin.api.request.OverrideWaiverStatusRequest;
import com.dtached.admin.api.request.UpdatePlayerPhotoRequest;
import com.dtached.admin.api.request.UpdatePlayerStatsRequest;
import com.dtached.admin.api.request.UpdatePricingTierRequest;
import com.dtached.admin.api.request.UpdateScoutingProfileRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.admin.application.service.AdminPlayerService;
import com.dtached.audit.application.service.AuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.player.domain.entity.Player;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPlayerController {

    private final AdminPlayerService adminPlayerService;
    private final AuditService auditService;
    private final PlayerMapper playerMapper;

    @GetMapping("/players")
    public ResponseEntity<?> getAllPlayers(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String position
    ) {
        return ResponseEntity.ok(playerMapper.toDTOList(adminPlayerService.getPlayers(status, position)));
    }

    @PostMapping("/players")
    public ResponseEntity<PlayerDTO> createPlayer(@Valid @RequestBody AdminPlayerUpsertRequest data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminPlayerService.createPlayer(data));
    }

    @PutMapping("/players/{id}")
    public ResponseEntity<PlayerDTO> editPlayer(
            @PathVariable Long id,
            @Valid @RequestBody AdminPlayerUpsertRequest data
    ) {
        return ResponseEntity.ok(adminPlayerService.updatePlayer(id, data));
    }

    /**
     * Persist a player's admin-entered season stat totals (#976). Matches the
     * dashboard stat editor's {@code POST /admin/stats/update} call.
     */
    @PostMapping("/stats/update")
    public ResponseEntity<PlayerDTO> updatePlayerStats(@Valid @RequestBody UpdatePlayerStatsRequest data) {
        return ResponseEntity.ok(adminPlayerService.updateStats(data));
    }

    /**
     * Set a player's headshot / card photo (#975). Dedicated endpoint so the
     * upload never disturbs name/team (the upsert path would release the player
     * from their team when no teamId is sent).
     */
    @PutMapping("/players/{id}/photo")
    public ResponseEntity<PlayerDTO> updatePlayerPhoto(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePlayerPhotoRequest data) {
        return ResponseEntity.ok(adminPlayerService.updatePhoto(id, data));
    }

    @PostMapping("/players/{id}/verify")
    public ResponseEntity<?> graceVerifyPlayer(@PathVariable Long id) {
        adminPlayerService.graceVerifyPlayer(id);
        return ResponseEntity.ok(Map.of("message", "Player verified (grace)", "playerId", id));
    }

    @DeleteMapping("/players/{playerId}")
    public ResponseEntity<Void> deletePlayer(@PathVariable Long playerId) {
        adminPlayerService.deletePlayer(playerId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Admin write surface for the scouting profile (issue #773 / F.7).
     *
     * <p>Every field on the request body is optional — admins can patch a
     * single field (e.g. just {@code graduationYear}) without resending the
     * rest of the profile.
     */
    @PutMapping("/players/{id}/scouting-profile")
    public ResponseEntity<PlayerDTO> updateScoutingProfile(
            @PathVariable Long id,
            @Valid @RequestBody UpdateScoutingProfileRequest data,
            Authentication auth) {
        return ResponseEntity.ok(adminPlayerService.updateScoutingProfile(id, data, auth.getName()));
    }

    @PutMapping("/pricing-tiers/{id}")
    public ResponseEntity<?> updatePricingTier(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePricingTierRequest data
    ) {
        return ResponseEntity.ok(adminPlayerService.updatePricingTier(id, data));
    }

    @PutMapping("/{playerId}/waiver-status")
    public ResponseEntity<?> overrideWaiverStatus(
            @PathVariable Long playerId,
            @Valid @RequestBody OverrideWaiverStatusRequest data,
            Authentication auth) {
        adminPlayerService.overrideWaiverStatus(playerId, data.getStatus(), auth.getName());
        return ResponseEntity.ok(Map.of("message", "Waiver status updated to " + data.getStatus()));
    }

    @PutMapping("/{playerId}/verify")
    public ResponseEntity<?> forceVerifyPlayer(
            @PathVariable Long playerId,
            Authentication auth) {
        adminPlayerService.forceVerifyPlayer(playerId, auth.getName());
        return ResponseEntity.ok(Map.of("message", "Player verified"));
    }
}
