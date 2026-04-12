package com.dtached.dtached.controller;

import com.dtached.dtached.dto.AdminPlayerUpsertRequest;
import com.dtached.dtached.dto.PlayerDTO;
import com.dtached.dtached.mapper.PlayerMapper;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.PricingTierRepository;
import com.dtached.dtached.service.AdminService;
import com.dtached.dtached.service.AuditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPlayerController {

    private final AdminService adminService;
    private final AuditService auditService;
    private final PlayerRepository playerRepository;
    private final PricingTierRepository pricingTierRepository;
    private final PlayerMapper playerMapper;

    @GetMapping("/players")
    public ResponseEntity<?> getAllPlayers(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String position
    ) {
        List<Player> players;
        if (status != null && position != null) {
            players = playerRepository.findByStatusAndPosition(status, position);
        } else if (status != null) {
            players = playerRepository.findByStatus(status);
        } else {
            players = playerRepository.findAll();
        }
        return ResponseEntity.ok(playerMapper.toDTOList(players));
    }

    @PostMapping("/players")
    public ResponseEntity<PlayerDTO> createPlayer(@Valid @RequestBody AdminPlayerUpsertRequest data) {
        return ResponseEntity.ok(adminService.createPlayer(data));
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
        var player = playerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
        return ResponseEntity.ok(Map.of("message", "Player verified (grace)", "playerId", id));
    }

    @DeleteMapping("/players/{playerId}")
    public ResponseEntity<?> deletePlayer(@PathVariable Long playerId) {
        adminService.deletePlayer(playerId);
        return ResponseEntity.ok(Map.of("message", "Player deleted"));
    }

    @org.springframework.cache.annotation.CacheEvict(value = "paymentTiers", allEntries = true)
    @PutMapping("/pricing-tiers/{id}")
    public ResponseEntity<?> updatePricingTier(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body
    ) {
        var tier = pricingTierRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Pricing tier not found"));
        if (body.containsKey("priceCents")) {
            tier.setPriceCents(((Number) body.get("priceCents")).intValue());
        }
        if (body.containsKey("description")) {
            tier.setDescription((String) body.get("description"));
        }
        if (body.containsKey("isActive")) {
            tier.setIsActive((Boolean) body.get("isActive"));
        }
        pricingTierRepository.save(tier);
        return ResponseEntity.ok(tier);
    }

    @PutMapping("/{playerId}/waiver-status")
    public ResponseEntity<?> overrideWaiverStatus(
            @PathVariable Long playerId,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String newStatus = body.getOrDefault("status", "SIGNED");
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        player.setWaiverStatus(newStatus);
        if ("SIGNED".equals(newStatus)) {
            player.setWaiverSignedAt(LocalDateTime.now());
        }
        playerRepository.save(player);

        auditService.logAction("PLAYERS", playerId, "WAIVER_OVERRIDE", null, null,
                "Admin " + auth.getName() + " set waiver status to " + newStatus);

        return ResponseEntity.ok(Map.of("message", "Waiver status updated to " + newStatus));
    }

    @PutMapping("/{playerId}/verify")
    public ResponseEntity<?> forceVerifyPlayer(
            @PathVariable Long playerId,
            Authentication auth) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        player.setIsVerified(true);
        playerRepository.save(player);

        auditService.logAction("PLAYERS", playerId, "FORCE_VERIFY", null, null,
                "Admin " + auth.getName() + " force-verified player " + player.getFirstName() + " " + player.getLastName());

        return ResponseEntity.ok(Map.of("message", "Player verified"));
    }
}
