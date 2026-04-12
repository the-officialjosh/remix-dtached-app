package com.dtached.dtached.controller;

import com.dtached.dtached.dto.PlayerInterestDTO;
import com.dtached.dtached.dto.RosterMovementDTO;
import com.dtached.dtached.dto.TeamRequestDTO;
import com.dtached.dtached.model.PlatformSetting;
import com.dtached.dtached.repository.PlatformSettingRepository;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.RosterMovementRepository;
import com.dtached.dtached.repository.TeamRequestRepository;
import com.dtached.dtached.service.AuditService;
import com.dtached.dtached.service.EmailService;
import com.dtached.dtached.service.MatchingService;
import com.dtached.dtached.service.TransferService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOperationsController {

    private final TeamRequestRepository teamRequestRepository;
    private final PlayerRepository playerRepository;
    private final MatchingService matchingService;
    private final TransferService transferService;
    private final PlatformSettingRepository platformSettingRepository;
    private final RosterMovementRepository rosterMovementRepository;
    private final EmailService emailService;
    private final AuditService auditService;

    // ─── Support Reply ───

    @PostMapping("/support/reply")
    public ResponseEntity<?> sendSupportReply(@RequestBody Map<String, String> body) {
        String to = body.get("to");
        String recipientName = body.get("recipientName");
        String originalSubject = body.get("originalSubject");
        String originalMessage = body.get("originalMessage");
        String replyBody = body.get("replyBody");

        if (to == null || to.isBlank() || replyBody == null || replyBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Email and reply body are required"));
        }

        emailService.sendAdminReply(to, recipientName, originalSubject, originalMessage, replyBody);
        auditService.logAction("SUPPORT", null, "REPLY", null, null,
                "Admin replied to support message from " + to + " — Subject: " + (originalSubject != null ? originalSubject : "N/A"));

        return ResponseEntity.ok(Map.of("message", "Reply sent to " + to));
    }

    // ─── Request Approvals (JOIN + TRANSFER) ───

    @GetMapping("/requests")
    public ResponseEntity<List<TeamRequestDTO>> getPendingRequests() {
        return ResponseEntity.ok(teamRequestRepository.findByStatus("PENDING")
                .stream().map(TeamRequestDTO::from).toList());
    }

    @PutMapping("/requests/{id}/approve")
    public ResponseEntity<?> approveRequest(@PathVariable Long id) {
        var request = teamRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if ("TRANSFER".equals(request.getRequestType())) {
            transferService.approveTransfer(id);
        } else {
            var player = request.getPlayer();
            player.setTeam(request.getTeam());
            player.setStatus("ON_TEAM");
            playerRepository.save(player);
            request.setStatus("APPROVED");
            teamRequestRepository.save(request);
        }
        return ResponseEntity.ok(Map.of("message", "Request approved"));
    }

    @PutMapping("/requests/{id}/reject")
    public ResponseEntity<?> rejectRequest(@PathVariable Long id) {
        var request = teamRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if ("TRANSFER".equals(request.getRequestType())) {
            transferService.rejectTransfer(id);
        } else {
            request.setStatus("REJECTED");
            teamRequestRepository.save(request);
        }
        return ResponseEntity.ok(Map.of("message", "Request rejected"));
    }

    // ─── Match Approvals ───

    @GetMapping("/matches")
    public ResponseEntity<List<PlayerInterestDTO>> getMutualMatches() {
        return ResponseEntity.ok(matchingService.getMutualMatches()
                .stream().map(PlayerInterestDTO::from).toList());
    }

    @PutMapping("/matches/{id}/approve")
    public ResponseEntity<?> approveMatch(@PathVariable Long id) {
        matchingService.adminApproveMatch(id);
        return ResponseEntity.ok(Map.of("message", "Match approved — player assigned to team"));
    }

    @PutMapping("/matches/{id}/reject")
    public ResponseEntity<?> rejectMatch(@PathVariable Long id) {
        matchingService.adminRejectMatch(id);
        return ResponseEntity.ok(Map.of("message", "Match rejected"));
    }

    // ─── Platform Settings ───

    @GetMapping("/settings")
    public ResponseEntity<?> getSettings() {
        var settings = platformSettingRepository.findAll();
        var map = new LinkedHashMap<String, String>();
        for (var s : settings) map.put(s.getSettingKey(), s.getSettingValue());
        return ResponseEntity.ok(map);
    }

    @org.springframework.cache.annotation.CacheEvict(value = "featureFlags", allEntries = true)
    @PutMapping("/settings")
    public ResponseEntity<?> updateSettings(@RequestBody Map<String, String> updates) {
        for (var entry : updates.entrySet()) {
            var setting = platformSettingRepository.findById(entry.getKey())
                    .orElse(PlatformSetting.builder()
                            .settingKey(entry.getKey()).build());
            setting.setSettingValue(entry.getValue());
            setting.setUpdatedAt(LocalDateTime.now());
            platformSettingRepository.save(setting);
        }
        return ResponseEntity.ok(Map.of("message", "Settings updated"));
    }

    // ─── Roster Movement Audit Trail ───

    @GetMapping("/roster-movements")
    public ResponseEntity<List<RosterMovementDTO>> getRosterMovements() {
        return ResponseEntity.ok(rosterMovementRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(RosterMovementDTO::from).toList());
    }
}
