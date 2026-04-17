package com.dtached.controller;

import com.dtached.dto.AdminPlayerUpsertRequest;
import com.dtached.dto.PlayerDTO;
import com.dtached.mapper.PlayerMapper;
import com.dtached.service.AdminService;
import com.dtached.service.AuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPlayerController {

    private final AdminService adminService;
    private final AuditService auditService;
    private final PlayerMapper playerMapper;

    @GetMapping("/players")
    public ResponseEntity<?> getAllPlayers(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String position
    ) {
        return ResponseEntity.ok(playerMapper.toDTOList(adminService.getPlayers(status, position)));
    }

    @PostMapping("/players")
    public ResponseEntity<PlayerDTO> createPlayer(@Valid @RequestBody AdminPlayerUpsertRequest data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createPlayer(data));
    }

    @PutMapping("/players/{id}")
    public ResponseEntity<PlayerDTO> editPlayer(
            @PathVariable Long id,
            @Valid @RequestBody AdminPlayerUpsertRequest data
    ) {
        return ResponseEntity.ok(adminService.updatePlayer(id, data));
    }

    @PostMapping("/players/{id}/verify")
    public ResponseEntity<?> graceVerifyPlayer(@PathVariable Long id) {
        adminService.graceVerifyPlayer(id);
        return ResponseEntity.ok(Map.of("message", "Player verified (grace)", "playerId", id));
    }

    @DeleteMapping("/players/{playerId}")
    public ResponseEntity<Void> deletePlayer(@PathVariable Long playerId) {
        adminService.deletePlayer(playerId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/pricing-tiers/{id}")
    public ResponseEntity<?> updatePricingTier(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(adminService.updatePricingTier(id, body));
    }

    @PutMapping("/{playerId}/waiver-status")
    public ResponseEntity<?> overrideWaiverStatus(
            @PathVariable Long playerId,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String newStatus = body.getOrDefault("status", "SIGNED");
        adminService.overrideWaiverStatus(playerId, newStatus, auth.getName());
        return ResponseEntity.ok(Map.of("message", "Waiver status updated to " + newStatus));
    }

    @PutMapping("/{playerId}/verify")
    public ResponseEntity<?> forceVerifyPlayer(
            @PathVariable Long playerId,
            Authentication auth) {
        adminService.forceVerifyPlayer(playerId, auth.getName());
        return ResponseEntity.ok(Map.of("message", "Player verified"));
    }
}
