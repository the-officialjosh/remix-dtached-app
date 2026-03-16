package com.dtached.dtached.controller;

import com.dtached.dtached.dto.PlayerSummaryDTO;
import com.dtached.dtached.dto.TeamDTO;
import com.dtached.dtached.model.TeamRequest;
import com.dtached.dtached.model.TeamStaff;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.repository.TeamStaffRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.PlayerService;
import com.dtached.dtached.service.MembershipService;
import com.dtached.dtached.service.TeamOnboardingService;
import com.dtached.dtached.service.TeamRequestService;
import com.dtached.dtached.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class CoachController {

    private final TeamService teamService;
    private final PlayerService playerService;
    private final TeamRequestService teamRequestService;
    private final TeamOnboardingService teamOnboardingService;
    private final MembershipService membershipService;
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;

    // ---- Team management ----
    // Teams are now provisioned by admin, not self-registered by coaches

    @GetMapping("/api/my/team")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<TeamDTO> getMyTeam(Authentication auth) {
        return ResponseEntity.ok(teamService.getMyTeam(auth.getName()));
    }

    /** Multi-team aware: get a specific team by ID (must be staff on it). */
    @GetMapping("/api/my/team/{teamId}")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<TeamDTO> getTeamById(Authentication auth, @PathVariable Long teamId) {
        return ResponseEntity.ok(teamService.getTeamById(auth.getName(), teamId));
    }

    @PutMapping("/api/my/team")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<TeamDTO> updateMyTeam(
            Authentication auth,
            @RequestBody Map<String, Object> body
    ) {
        return ResponseEntity.ok(teamService.updateMyTeam(auth.getName(), body));
    }

    @GetMapping("/api/my/team/payment-summary")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, Object>> getMyTeamPaymentSummary(Authentication auth) {
        return ResponseEntity.ok(teamService.getMyTeamPaymentSummary(auth.getName()));
    }

    @PutMapping("/api/my/team/roster/lock")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> lockRoster(Authentication auth) {
        teamService.lockRoster(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Roster locked"));
    }

    @PostMapping("/api/players/confirm-jersey")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> confirmJersey(
            Authentication auth,
            @RequestBody Map<String, Long> body
    ) {
        Long playerId = body.get("playerId");
        if (playerId == null) throw new IllegalArgumentException("playerId is required");
        teamService.confirmJersey(auth.getName(), playerId);
        return ResponseEntity.ok(Map.of("message", "Jersey confirmed"));
    }

    // ---- Free agents ----

    @GetMapping("/api/free-agents")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<List<PlayerSummaryDTO>> getFreeAgents(
            @RequestParam(required = false) String position
    ) {
        return ResponseEntity.ok(playerService.getFreeAgents(position, false));
    }

    // ---- Team requests ----

    @PostMapping("/api/team-requests/{playerId}")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> sendRequest(
            Authentication auth,
            @PathVariable Long playerId
    ) {
        teamRequestService.sendRequest(auth.getName(), playerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Request sent"));
    }

    // ---- Player request handling (player endpoints) ----

    @GetMapping("/api/my/requests")
    public ResponseEntity<List<TeamRequest>> getMyRequests(Authentication auth) {
        return ResponseEntity.ok(teamRequestService.getPlayerRequests(auth.getName()));
    }

    @PutMapping("/api/team-requests/{id}/accept")
    public ResponseEntity<Map<String, String>> acceptRequest(
            Authentication auth,
            @PathVariable Long id
    ) {
        teamRequestService.acceptRequest(auth.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Request accepted — you're on the team!"));
    }

    @PutMapping("/api/team-requests/{id}/reject")
    public ResponseEntity<Map<String, String>> rejectRequest(
            Authentication auth,
            @PathVariable Long id
    ) {
        teamRequestService.rejectRequest(auth.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Request rejected"));
    }

    // ---- Player release ----

    @DeleteMapping("/api/my/team/players/{playerId}")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> releasePlayer(
            Authentication auth,
            @PathVariable Long playerId
    ) {
        playerService.releasePlayer(auth.getName(), playerId);
        return ResponseEntity.ok(Map.of("message", "Player released from roster"));
    }

    // ---- Roster unlock ----

    @PutMapping("/api/my/team/roster/unlock")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> unlockRoster(Authentication auth) {
        teamService.unlockRoster(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Roster unlocked"));
    }

    // ---- Coach pending join requests (from invite codes) ----

    @GetMapping("/api/my/team/requests")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<List<TeamRequest>> getCoachPendingRequests(Authentication auth) {
        return ResponseEntity.ok(teamRequestService.getCoachPendingRequests(auth.getName()));
    }

    @PutMapping("/api/my/team/requests/{id}/approve")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> coachApproveRequest(
            Authentication auth,
            @PathVariable Long id
    ) {
        teamRequestService.coachApproveRequest(auth.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Player approved and added to roster"));
    }

    @PutMapping("/api/my/team/requests/{id}/reject")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> coachRejectRequest(
            Authentication auth,
            @PathVariable Long id
    ) {
        teamRequestService.coachRejectRequest(auth.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Join request rejected"));
    }

    // ---- Player football profile editing (permission-split) ----

    @PutMapping("/api/my/team/players/{playerId}/football-profile")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> editPlayerFootballProfile(
            Authentication auth,
            @PathVariable Long playerId,
            @RequestBody Map<String, String> body
    ) {
        playerService.updateFootballProfile(auth.getName(), playerId, body);
        return ResponseEntity.ok(Map.of("message", "Player football profile updated"));
    }

    // ---- Team Tag Join ----

    @PostMapping("/api/teams/join-by-tag")
    public ResponseEntity<?> joinByTeamTag(
            Authentication auth,
            @RequestBody Map<String, String> body
    ) {
        String teamTag = body.get("teamTag");
        if (teamTag == null || teamTag.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Team tag is required"));
        }
        try {
            User user = userRepository.findByEmail(auth.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            var staff = teamOnboardingService.joinByTeamTag(teamTag, user);
            return ResponseEntity.ok(Map.of(
                    "message", "Joined team as " + staff.getRole().name().replace("_", " "),
                    "teamId", staff.getTeam().getId().toString(),
                    "role", staff.getRole().name()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // ---- Invite Code Regeneration ----

    @PostMapping("/api/my/team/regenerate-invite-code")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> regenerateInviteCode(Authentication auth) {
        String newCode = teamService.regenerateInviteCode(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Invite code regenerated", "inviteCode", newCode));
    }

    @PostMapping("/api/divisions/{divisionId}/regenerate-codes")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<?> regenerateDivisionCodes(@PathVariable Long divisionId, Authentication auth) {
        membershipService.regenerateDivisionInviteCodes(divisionId, auth.getName());
        return ResponseEntity.ok(Map.of("message", "Division invite codes regenerated"));
    }

    // ---- Staff Management (HEAD_COACH only) ----

    @GetMapping("/api/my/team/staff")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<?> getMyTeamStaff(Authentication auth) {
        TeamDTO team = teamService.getMyTeam(auth.getName());
        return ResponseEntity.ok(teamOnboardingService.getTeamStaff(team.getId()));
    }

    @PutMapping("/api/my/team/staff/{staffId}/role")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> changeStaffRole(
            Authentication auth,
            @PathVariable Long staffId,
            @RequestBody Map<String, String> body
    ) {
        User requester = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        TeamDTO team = teamService.getMyTeam(auth.getName());
        String roleStr = body.get("role");
        TeamStaffRole newRole = TeamStaffRole.valueOf(roleStr);
        teamOnboardingService.changeStaffRole(staffId, newRole, requester, team.getId());
        return ResponseEntity.ok(Map.of("message", "Role updated"));
    }

    @DeleteMapping("/api/my/team/staff/{staffId}")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> removeStaff(
            Authentication auth,
            @PathVariable Long staffId
    ) {
        User requester = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        TeamDTO team = teamService.getMyTeam(auth.getName());
        teamOnboardingService.removeStaff(staffId, requester, team.getId());
        return ResponseEntity.ok(Map.of("message", "Staff member removed"));
    }

    @PutMapping("/api/my/team/staff/{staffId}/promote-head-coach")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> transferHeadCoach(
            Authentication auth,
            @PathVariable Long staffId
    ) {
        User requester = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        TeamDTO team = teamService.getMyTeam(auth.getName());
        teamOnboardingService.transferHeadCoach(staffId, requester, team.getId());
        return ResponseEntity.ok(Map.of("message", "Head Coach role transferred"));
    }

    // ---- My Teams (multi-team support) ----

    @GetMapping("/api/my/teams")
    public ResponseEntity<List<Map<String, Object>>> getMyTeams(Authentication auth) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(user.getId());
        List<Map<String, Object>> teams = new java.util.ArrayList<>();
        for (TeamStaff s : staffEntries) {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", s.getTeam().getId());
            m.put("teamId", s.getTeam().getId());
            m.put("name", s.getTeam().getName());
            m.put("teamName", s.getTeam().getName());
            m.put("teamTag", s.getTeam().getTeamTag());
            m.put("city", s.getTeam().getCity());
            m.put("logoUrl", s.getTeam().getLogoUrl());
            m.put("role", s.getRole().name());
            teams.add(m);
        }
        return ResponseEntity.ok(teams);
    }

    // ---- Team Archival (soft-delete) ----

    @PutMapping("/api/my/team/archive")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> archiveTeam(Authentication auth) {
        teamService.archiveTeam(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Team archived. Contact admin to restore."));
    }
}
