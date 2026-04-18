package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.AdminTeamUpsertRequest;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.admin.application.service.AdminOnboardingService;
import com.dtached.admin.application.service.AdminTeamService;
import com.dtached.admin.application.service.AdminUserService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.application.service.TeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.team.api.response.OnboardingResultDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.api.response.TeamOnboardingDTO;
import com.dtached.team.api.response.TeamOnboardingRequestDTO;
import com.dtached.team.domain.entity.Team;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTeamController {

    private final AdminTeamService adminTeamService;
    private final AdminUserService adminUserService;
    private final TeamService teamService;
    private final TeamOnboardingService teamOnboardingService;
    private final AdminOnboardingService adminOnboardingService;
    private final TeamProvisioningFacade teamProvisioningFacade;
    private final PaymentQueryService paymentQueryService;

    // ─── Team CRUD ───

    @GetMapping("/teams")
    public ResponseEntity<List<TeamDTO>> getAllTeams() {
        return ResponseEntity.ok(adminTeamService.getAllTeams());
    }

    @PostMapping("/teams")
    public ResponseEntity<TeamDTO> createTeam(@Valid @RequestBody AdminTeamUpsertRequest data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminTeamService.createTeam(data));
    }

    @PutMapping("/teams/{id}")
    public ResponseEntity<TeamDTO> updateTeam(
            @PathVariable Long id,
            @Valid @RequestBody AdminTeamUpsertRequest data
    ) {
        return ResponseEntity.ok(adminTeamService.updateTeam(id, data));
    }

    @PutMapping("/teams/{id}/approve")
    public ResponseEntity<TeamDTO> approveTeam(@PathVariable Long id) {
        return ResponseEntity.ok(adminTeamService.approveTeam(id));
    }

    @PutMapping("/teams/{id}/reject")
    public ResponseEntity<TeamDTO> rejectTeam(@PathVariable Long id) {
        return ResponseEntity.ok(adminTeamService.rejectTeam(id));
    }

    @DeleteMapping("/teams/{teamId}")
    public ResponseEntity<Void> deleteTeam(@PathVariable Long teamId) {
        adminTeamService.deleteTeam(teamId);
        return ResponseEntity.noContent().build();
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
        try {
            adminTeamService.removeTeamStaff(teamId, staffId);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
        return ResponseEntity.noContent().build();
    }

    // ─── Team Onboarding ───

    @PostMapping("/teams/onboard")
    public ResponseEntity<OnboardingResultDTO> provisionTeam(
            @Valid @RequestBody TeamOnboardingDTO dto,
            Authentication auth
    ) {
        TeamProvisioningCommand command = new TeamProvisioningCommand(
                TeamDetails.fromAdminDto(dto),
                CoachDetails.fromAdminDto(dto),
                ProvisioningContext.adminDirect(resolveCallingAdmin(auth), null));
        ProvisionedTeam result = teamProvisioningFacade.provision(command);
        return ResponseEntity.status(201).body(result.toLegacyResult());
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
    public ResponseEntity<?> approveOnboardingRequest(@PathVariable Long id, Authentication auth) {
        try {
            ProvisionedTeam result = adminOnboardingService.approveAndMark(id, resolveCallingAdmin(auth));
            return ResponseEntity.ok(result.toLegacyResult());
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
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

    /**
     * Resolve the authenticated admin for audit attribution. Returns {@code null}
     * when the principal cannot be resolved (defence-in-depth — the
     * {@code @PreAuthorize} on the class already guarantees an admin is present).
     */
    private User resolveCallingAdmin(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return null;
        }
        return adminUserService.resolveCallingAdmin(auth.getName());
    }
}
