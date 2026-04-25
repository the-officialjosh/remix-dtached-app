package com.dtached.admin.api.controller;

import com.dtached.player.api.response.PlayerInterestDTO;
import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.admin.api.response.OperationsOverviewDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.admin.api.request.SupportReplyRequest;
import com.dtached.admin.api.request.UpdateSettingsRequest;
import com.dtached.admin.application.service.AdminOperationsService;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.EmailPort;
import com.dtached.event.application.service.MatchingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminOperationsController {

    private final AdminOperationsService adminOperationsService;
    private final MatchingService matchingService;
    private final EmailPort emailPort;
    private final AuditService auditService;

    // ─── Support Reply ───

    @PostMapping("/support/reply")
    public ResponseEntity<?> sendSupportReply(@Valid @RequestBody SupportReplyRequest request) {
        emailPort.sendAdminReply(
                request.getTo(), request.getRecipientName(),
                request.getOriginalSubject(), request.getOriginalMessage(),
                request.getReplyBody());
        auditService.logAction("SUPPORT", null, "REPLY", null, null,
                "Admin replied to support message from " + request.getTo() + " — Subject: "
                        + (request.getOriginalSubject() != null ? request.getOriginalSubject() : "N/A"));

        return ResponseEntity.ok(Map.of("message", "Reply sent to " + request.getTo()));
    }

    // ─── Request Approvals (JOIN + TRANSFER) ───

    @GetMapping("/requests")
    public ResponseEntity<List<TeamRequestDTO>> getPendingRequests() {
        return ResponseEntity.ok(adminOperationsService.getPendingRequests());
    }

    @PutMapping("/requests/{id}/approve")
    public ResponseEntity<?> approveRequest(@PathVariable Long id) {
        adminOperationsService.approveRequest(id);
        return ResponseEntity.ok(Map.of("message", "Request approved"));
    }

    @PutMapping("/requests/{id}/reject")
    public ResponseEntity<?> rejectRequest(@PathVariable Long id) {
        adminOperationsService.rejectRequest(id);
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
        return ResponseEntity.ok(adminOperationsService.getAllSettings());
    }

    @org.springframework.cache.annotation.CacheEvict(value = "featureFlags", allEntries = true)
    @PutMapping("/settings")
    public ResponseEntity<?> updateSettings(@Valid @RequestBody UpdateSettingsRequest request) {
        adminOperationsService.updateSettings(request.getSettings());
        return ResponseEntity.ok(Map.of("message", "Settings updated"));
    }

    // ─── Roster Movement Audit Trail ───

    @GetMapping("/roster-movements")
    public ResponseEntity<List<RosterMovementDTO>> getRosterMovements() {
        return ResponseEntity.ok(adminOperationsService.getRosterMovements());
    }

    // ─── Operations Overview (issue #799) ───

    @GetMapping("/ops/overview")
    public ResponseEntity<OperationsOverviewDTO> getOperationsOverview() {
        return ResponseEntity.ok(adminOperationsService.getOperationsOverview());
    }
}
