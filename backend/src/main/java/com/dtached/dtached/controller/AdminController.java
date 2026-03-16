package com.dtached.dtached.controller;

import com.dtached.dtached.dto.*;
import com.dtached.dtached.mapper.PlayerMapper;
import com.dtached.dtached.model.TeamRequest;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.TeamRequestRepository;
import com.dtached.dtached.service.AdminService;
import com.dtached.dtached.service.MatchingService;
import com.dtached.dtached.service.PaymentService;
import com.dtached.dtached.service.TeamOnboardingService;
import com.dtached.dtached.service.TransferService;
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
public class AdminController {

    private final AdminService adminService;
    private final TeamRequestRepository teamRequestRepository;
    private final PlayerRepository playerRepository;
    private final com.dtached.dtached.repository.UserRepository userRepository;
    private final MatchingService matchingService;
    private final TransferService transferService;
    private final TeamOnboardingService teamOnboardingService;
    private final PaymentService paymentService;
    private final com.dtached.dtached.service.TeamService teamService;
    private final com.dtached.dtached.repository.TeamStaffRepository teamStaffRepository;
    private final com.dtached.dtached.repository.PlatformSettingRepository platformSettingRepository;
    private final com.dtached.dtached.repository.RosterMovementRepository rosterMovementRepository;
    private final com.dtached.dtached.repository.PricingTierRepository pricingTierRepository;
    private final com.dtached.dtached.service.EmailService emailService;
    private final com.dtached.dtached.service.AuditService auditService;
    private final com.dtached.dtached.security.JwtService jwtService;
    private final PlayerMapper playerMapper;

    // ─── Support Reply ───

    /**
     * Admin: send a reply email to a support/contact message.
     */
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

    // ─── Dashboard ───
    @GetMapping("/dashboard")
    public ResponseEntity<DashboardStatsDTO> getDashboard() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    /** Recent user registrations for dashboard feed */
    @GetMapping("/recent-activity")
    public ResponseEntity<List<ActivityFeedItemDTO>> getRecentActivity() {
        var recentUsers = userRepository.findTop10ByOrderByCreatedAtDesc();
        var feed = recentUsers.stream().map(u -> ActivityFeedItemDTO.builder()
                .type("registration")
                .name(((u.getFirstName() != null ? u.getFirstName() : "") + " " + (u.getLastName() != null ? u.getLastName() : "")).trim())
                .email(u.getEmail())
                .role(u.getRole() != null ? u.getRole().name() : "UNSET")
                .createdAt(u.getCreatedAt())
                .build()
        ).toList();
        return ResponseEntity.ok(feed);
    }

    // ─── Team Management ───
    @GetMapping("/teams")
    public ResponseEntity<List<TeamDTO>> getAllTeams() {
        return ResponseEntity.ok(adminService.getAllTeams());
    }

    @PostMapping("/teams")
    public ResponseEntity<TeamDTO> createTeam(@Valid @RequestBody AdminTeamUpsertRequest data) {
        return ResponseEntity.ok(adminService.createTeam(data));
    }

    @PutMapping("/teams/{id}/approve")
    public ResponseEntity<TeamDTO> approveTeam(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.approveTeam(id));
    }

    @PutMapping("/teams/{id}")
    public ResponseEntity<TeamDTO> updateTeam(
            @PathVariable Long id,
            @Valid @RequestBody AdminTeamUpsertRequest data
    ) {
        return ResponseEntity.ok(adminService.updateTeam(id, data));
    }

    @PutMapping("/teams/{id}/reject")
    public ResponseEntity<TeamDTO> rejectTeam(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.rejectTeam(id));
    }

    /** Regenerate a team's tag (invalidates old tag immediately) */
    @PostMapping("/teams/{id}/regenerate-tag")
    public ResponseEntity<Map<String, String>> regenerateTeamTag(@PathVariable Long id) {
        String newTag = teamService.regenerateTeamTag(id);
        return ResponseEntity.ok(Map.of("message", "Team tag regenerated", "teamTag", newTag));
    }

    // ─── Player Management ───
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

    /** Grace verification — admin manually verifies a player without payment */
    @PostMapping("/players/{id}/verify")
    public ResponseEntity<?> graceVerifyPlayer(@PathVariable Long id) {
        var player = playerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        player.setIsVerified(true);
        playerRepository.save(player);
        return ResponseEntity.ok(Map.of("message", "Player verified (grace)", "playerId", id));
    }

    /** Update a pricing tier (price, description) */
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

    /** All players with optional filters */
    @GetMapping("/players")
    public ResponseEntity<?> getAllPlayers(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String position
    ) {
        List<com.dtached.dtached.model.Player> players;
        if (status != null && position != null) {
            players = playerRepository.findByStatusAndPosition(status, position);
        } else if (status != null) {
            players = playerRepository.findByStatus(status);
        } else {
            players = playerRepository.findAll();
        }
        return ResponseEntity.ok(playerMapper.toDTOList(players));
    }

    // ─── Games & Stats ───
    @PostMapping("/games")
    public ResponseEntity<GameDTO> createGame(@RequestBody GameDTO data) {
        return ResponseEntity.ok(adminService.createOrUpdateGame(data));
    }

    @GetMapping("/games")
    public ResponseEntity<List<GameDTO>> getAllGames() {
        return ResponseEntity.ok(adminService.getAllGames());
    }

    @PostMapping("/stats/update")
    public ResponseEntity<Map<String, String>> updateStats(@RequestBody Map<String, Object> body) {
        Long playerId = Long.valueOf(body.get("playerId").toString());
        @SuppressWarnings("unchecked")
        Map<String, Integer> stats = (Map<String, Integer>) body.get("stats");
        adminService.updatePlayerStats(playerId, stats);
        return ResponseEntity.ok(Map.of("message", "Stats updated"));
    }

    // ─── Request Approvals (JOIN + TRANSFER) ───
    /** All pending requests */
    @GetMapping("/requests")
    public ResponseEntity<List<TeamRequestDTO>> getPendingRequests() {
        return ResponseEntity.ok(teamRequestRepository.findByStatus("PENDING")
                .stream().map(TeamRequestDTO::from).toList());
    }

    /** Approve a join or transfer request */
    @PutMapping("/requests/{id}/approve")
    public ResponseEntity<?> approveRequest(@PathVariable Long id) {
        TeamRequest request = teamRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Request not found"));

        if ("TRANSFER".equals(request.getRequestType())) {
            transferService.approveTransfer(id);
        } else {
            // JOIN request — assign player to team
            var player = request.getPlayer();
            player.setTeam(request.getTeam());
            player.setStatus("ON_TEAM");
            playerRepository.save(player);
            request.setStatus("APPROVED");
            teamRequestRepository.save(request);
        }
        return ResponseEntity.ok(Map.of("message", "Request approved"));
    }

    /** Reject a request */
    @PutMapping("/requests/{id}/reject")
    public ResponseEntity<?> rejectRequest(@PathVariable Long id) {
        TeamRequest request = teamRequestRepository.findById(id)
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
    /** All mutual matches waiting for admin */
    @GetMapping("/matches")
    public ResponseEntity<List<PlayerInterestDTO>> getMutualMatches() {
        return ResponseEntity.ok(matchingService.getMutualMatches()
                .stream().map(PlayerInterestDTO::from).toList());
    }

    /** Approve a mutual match — player joins team */
    @PutMapping("/matches/{id}/approve")
    public ResponseEntity<?> approveMatch(@PathVariable Long id) {
        matchingService.adminApproveMatch(id);
        return ResponseEntity.ok(Map.of("message", "Match approved — player assigned to team"));
    }

    /** Reject a mutual match */
    @PutMapping("/matches/{id}/reject")
    public ResponseEntity<?> rejectMatch(@PathVariable Long id) {
        matchingService.adminRejectMatch(id);
        return ResponseEntity.ok(Map.of("message", "Match rejected"));
    }

    // ─── Team Onboarding ───

    /** Provision a new team with coach + manager accounts */
    @PostMapping("/teams/onboard")
    public ResponseEntity<OnboardingResultDTO> provisionTeam(@Valid @RequestBody TeamOnboardingDTO dto) {
        return ResponseEntity.status(201).body(teamOnboardingService.provisionTeam(dto));
    }

    /** Re-send provisioning email to the head coach of a team */
    @PostMapping("/teams/{id}/resend-provisioning")
    public ResponseEntity<Map<String, String>> resendProvisioningEmail(@PathVariable Long id) {
        try {
            teamOnboardingService.resendProvisioningEmail(id);
            return ResponseEntity.ok(Map.of("message", "Provisioning email resent"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** List all onboarding requests */
    @GetMapping("/onboarding-requests")
    public ResponseEntity<List<TeamOnboardingRequestDTO>> getOnboardingRequests() {
        return ResponseEntity.ok(teamOnboardingService.getAllRequests()
                .stream().map(TeamOnboardingRequestDTO::from).toList());
    }

    /** Reject an onboarding request */
    @PutMapping("/onboarding-requests/{id}/reject")
    public ResponseEntity<Map<String, String>> rejectOnboardingRequest(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String notes = body != null ? body.getOrDefault("notes", "") : "";
        teamOnboardingService.rejectRequest(id, notes);
        return ResponseEntity.ok(Map.of("message", "Onboarding request rejected"));
    }

    /** Team-level payment summary */
    @GetMapping("/teams/{id}/payment-summary")
    public ResponseEntity<Map<String, Object>> getTeamPaymentSummary(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getTeamPaymentSummary(id));
    }

    // ========== USER MANAGEMENT ==========

    /** List all users with optional role and search filters */
    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String search
    ) {
        String roleStr = (role != null && !role.isBlank()) ? role : null;
        String searchTerm = (search != null && !search.isBlank()) ? search : null;
        var users = userRepository.searchUsers(roleStr, searchTerm);
        return ResponseEntity.ok(users.stream().map(AdminUserDTO::from).toList());
    }

    /** Deactivate a user account */
    @PutMapping("/users/{userId}/deactivate")
    public ResponseEntity<?> deactivateUser(@PathVariable Long userId) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(false);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "User deactivated"));
    }

    /** Activate a user account */
    @PutMapping("/users/{userId}/activate")
    public ResponseEntity<?> activateUser(@PathVariable Long userId) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(true);
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("message", "User activated"));
    }

    /** Delete a user */
    @DeleteMapping("/users/{userId}")
    public ResponseEntity<?> deleteUser(@PathVariable Long userId) {
        adminService.deleteUser(userId);
        return ResponseEntity.ok(Map.of("message", "User deleted"));
    }

    /** Update user basic info (name) */
    @PutMapping("/users/{userId}")
    public ResponseEntity<?> updateUser(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (body.containsKey("firstName") && body.get("firstName") != null && !body.get("firstName").isBlank()) {
            user.setFirstName(body.get("firstName").trim());
        }
        if (body.containsKey("lastName") && body.get("lastName") != null && !body.get("lastName").isBlank()) {
            user.setLastName(body.get("lastName").trim());
        }
        userRepository.save(user);
        return ResponseEntity.ok(adminService.getUserDetail(userId));
    }

    /** Get user detail with team memberships and player profile */
    @GetMapping("/users/{userId}")
    public ResponseEntity<?> getUserDetail(@PathVariable Long userId) {
        return ResponseEntity.ok(adminService.getUserDetail(userId));
    }

    /** Change a user's platform role */
    @PutMapping("/users/{userId}/role")
    public ResponseEntity<?> changeUserRole(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        String roleStr = body.get("role");
        if (roleStr == null || roleStr.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Role is required"));
        }
        try {
            var newRole = com.dtached.dtached.model.enums.UserRole.valueOf(roleStr);
            adminService.changeUserRole(userId, newRole);
            return ResponseEntity.ok(Map.of("message", "Role updated to " + newRole));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid role: " + roleStr));
        }
    }

    /** Admin impersonation — generate a JWT as-if the target user logged in */
    @PostMapping("/users/{userId}/impersonate")
    public ResponseEntity<?> impersonateUser(@PathVariable Long userId, org.springframework.security.core.Authentication auth) {
        var target = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (target.getRole() == com.dtached.dtached.model.enums.UserRole.ADMIN) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", "Cannot impersonate another admin"));
        }
        String token = jwtService.generateToken(target.getEmail(), target.getRole().name(), target.getTokenVersion());
        auditService.logAction("USERS", target.getId(), "IMPERSONATE", null, null,
                "Admin " + auth.getName() + " impersonated user " + target.getEmail());
        return ResponseEntity.ok(java.util.Map.of(
                "token", token,
                "email", target.getEmail(),
                "role", target.getRole().name(),
                "firstName", target.getFirstName() != null ? target.getFirstName() : "",
                "lastName", target.getLastName() != null ? target.getLastName() : ""
        ));
    }

    /** Admin-triggered password reset — sets temp password + mustResetPassword flag */
    @PutMapping("/users/{userId}/reset-password")
    public ResponseEntity<?> adminResetPassword(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body
    ) {
        String tempPassword = body.get("tempPassword");
        if (tempPassword == null || tempPassword.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Temporary password is required"));
        }
        try {
            adminService.adminResetUserPassword(userId, tempPassword);
            return ResponseEntity.ok(Map.of("message", "Password reset. User must change it on next login."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ========== TEAM DELETE ==========

    /** Delete a team */
    @DeleteMapping("/teams/{teamId}")
    public ResponseEntity<?> deleteTeam(@PathVariable Long teamId) {
        adminService.deleteTeam(teamId);
        return ResponseEntity.ok(Map.of("message", "Team deleted"));
    }

    /** Restore an archived team back to APPROVED */
    @PutMapping("/teams/{teamId}/restore")
    public ResponseEntity<?> restoreTeam(@PathVariable Long teamId) {
        teamService.restoreTeam(teamId);
        return ResponseEntity.ok(Map.of("message", "Team restored"));
    }

    /** Get team staff list */
    @GetMapping("/teams/{teamId}/staff")
    public ResponseEntity<?> getTeamStaff(@PathVariable Long teamId) {
        return ResponseEntity.ok(teamOnboardingService.getTeamStaff(teamId));
    }

    /** Remove a staff member from team (admin override) */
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

    // ========== PLAYER DELETE ==========

    /** Delete a player */
    @DeleteMapping("/players/{playerId}")
    public ResponseEntity<?> deletePlayer(@PathVariable Long playerId) {
        adminService.deletePlayer(playerId);
        return ResponseEntity.ok(Map.of("message", "Player deleted"));
    }

    // ─── Platform Settings ───
    /** Get all platform settings as key→value map */
    @GetMapping("/settings")
    public ResponseEntity<?> getSettings() {
        var settings = platformSettingRepository.findAll();
        var map = new java.util.LinkedHashMap<String, String>();
        for (var s : settings) map.put(s.getSettingKey(), s.getSettingValue());
        return ResponseEntity.ok(map);
    }

    /** Upsert platform settings */
    @PutMapping("/settings")
    public ResponseEntity<?> updateSettings(@RequestBody Map<String, String> updates) {
        for (var entry : updates.entrySet()) {
            var setting = platformSettingRepository.findById(entry.getKey())
                    .orElse(com.dtached.dtached.model.PlatformSetting.builder()
                            .settingKey(entry.getKey()).build());
            setting.setSettingValue(entry.getValue());
            setting.setUpdatedAt(java.time.LocalDateTime.now());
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
