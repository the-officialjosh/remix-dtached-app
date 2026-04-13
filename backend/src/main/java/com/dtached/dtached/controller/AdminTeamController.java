package com.dtached.dtached.controller;

import com.dtached.dtached.dto.*;
import com.dtached.dtached.service.AdminService;
import com.dtached.dtached.service.PaymentQueryService;
import com.dtached.dtached.service.TeamOnboardingService;
import com.dtached.dtached.service.TeamService;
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
public class AdminTeamController {

    private final AdminService adminService;
    private final TeamService teamService;
    private final TeamOnboardingService teamOnboardingService;
    private final PaymentQueryService paymentQueryService;
    private final com.dtached.dtached.repository.TeamStaffRepository teamStaffRepository;
    private final com.dtached.dtached.repository.TeamRepository teamRepository;

    // ─── Team CRUD ───

    @GetMapping("/teams")
    public ResponseEntity<List<TeamDTO>> getAllTeams() {
        return ResponseEntity.ok(adminService.getAllTeams());
    }

    @PostMapping("/teams")
    public ResponseEntity<TeamDTO> createTeam(@Valid @RequestBody AdminTeamUpsertRequest data) {
        return ResponseEntity.ok(adminService.createTeam(data));
    }

    @PutMapping("/teams/{id}")
    public ResponseEntity<TeamDTO> updateTeam(
            @PathVariable Long id,
            @Valid @RequestBody AdminTeamUpsertRequest data
    ) {
        return ResponseEntity.ok(adminService.updateTeam(id, data));
    }

    @PutMapping("/teams/{id}/approve")
    public ResponseEntity<TeamDTO> approveTeam(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.approveTeam(id));
    }

    @PutMapping("/teams/{id}/reject")
    public ResponseEntity<TeamDTO> rejectTeam(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.rejectTeam(id));
    }

    @DeleteMapping("/teams/{teamId}")
    public ResponseEntity<?> deleteTeam(@PathVariable Long teamId) {
        adminService.deleteTeam(teamId);
        return ResponseEntity.ok(Map.of("message", "Team deleted"));
    }

    @PutMapping("/teams/{teamId}/restore")
    public ResponseEntity<?> restoreTeam(@PathVariable Long teamId) {
        teamService.restoreTeam(teamId);
        return ResponseEntity.ok(Map.of("message", "Team restored"));
    }

    @PostMapping("/teams/{id}/regenerate-tag")
    public ResponseEntity<Map<String, String>> regenerateTeamTag(@PathVariable Long id) {
        String newTag = teamService.regenerateTeamTag(id);
        return ResponseEntity.ok(Map.of("message", "Team tag regenerated", "teamTag", newTag));
    }

    // ─── Team Staff ───

    @GetMapping("/teams/{teamId}/staff")
    public ResponseEntity<?> getTeamStaff(@PathVariable Long teamId) {
        return ResponseEntity.ok(teamOnboardingService.getTeamStaff(teamId));
    }

    @DeleteMapping("/teams/{teamId}/staff/{staffId}")
    public ResponseEntity<?> removeTeamStaff(
            @PathVariable Long teamId,
            @PathVariable Long staffId
    ) {
        var target = teamStaffRepository.findById(staffId)
                .orElseThrow(() -> new RuntimeException("Staff not found"));
        if (!target.getTeam().getId().equals(teamId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Staff not on this team"));
        }
        teamStaffRepository.delete(target);
        return ResponseEntity.ok(Map.of("message", "Staff removed from team"));
    }

    // ─── Team Onboarding ───

    @PostMapping("/teams/onboard")
    public ResponseEntity<OnboardingResultDTO> provisionTeam(@Valid @RequestBody TeamOnboardingDTO dto) {
        return ResponseEntity.status(201).body(teamOnboardingService.provisionTeam(dto));
    }

    @PostMapping("/teams/{id}/resend-provisioning")
    public ResponseEntity<Map<String, String>> resendProvisioningEmail(@PathVariable Long id) {
        try {
            teamOnboardingService.resendProvisioningEmail(id);
            return ResponseEntity.ok(Map.of("message", "Provisioning email resent"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/onboarding-requests")
    public ResponseEntity<List<TeamOnboardingRequestDTO>> getOnboardingRequests() {
        return ResponseEntity.ok(teamOnboardingService.getAllRequests()
                .stream().map(TeamOnboardingRequestDTO::from).toList());
    }

    @PutMapping("/onboarding-requests/{id}/approve")
    public ResponseEntity<?> approveOnboardingRequest(@PathVariable Long id) {
        var request = teamOnboardingService.getAllRequests().stream()
                .filter(r -> r.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Onboarding request not found"));

        if (!"APPLIED".equals(request.getStatus())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Request is not pending"));
        }

        TeamOnboardingDTO dto = TeamOnboardingDTO.builder()
                .teamName(request.getTeamName())
                .city(request.getCity())
                .provinceState(request.getProvinceState())
                .coachEmail(request.getCoachEmail())
                .build();

        OnboardingResultDTO result = teamOnboardingService.provisionTeam(dto);

        // Link the provisioned team to the request
        var team = teamRepository.findById(result.getTeamId())
                .orElseThrow(() -> new RuntimeException("Provisioned team not found"));
        teamOnboardingService.markRequestApproved(id, team);

        return ResponseEntity.ok(result);
    }

    @PutMapping("/onboarding-requests/{id}/reject")
    public ResponseEntity<Map<String, String>> rejectOnboardingRequest(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String notes = body != null ? body.getOrDefault("notes", "") : "";
        teamOnboardingService.rejectRequest(id, notes);
        return ResponseEntity.ok(Map.of("message", "Onboarding request rejected"));
    }

    // ─── Team Payments ───

    @GetMapping("/teams/{id}/payment-summary")
    public ResponseEntity<Map<String, Object>> getTeamPaymentSummary(@PathVariable Long id) {
        return ResponseEntity.ok(paymentQueryService.getTeamPaymentSummary(id));
    }
}
