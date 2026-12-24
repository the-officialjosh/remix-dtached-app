package com.dtached.coach.api.controller;

import com.dtached.shared.domain.enums.Division;
import com.dtached.team.api.response.CoachTeamDTO;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.domain.entity.TeamRequest;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.coach.api.response.CoachTeamRegistrationsResponse;
import com.dtached.coach.application.service.CoachEventRegistrationService;
import com.dtached.coach.application.service.CoachPaymentDashboardService;
import com.dtached.coach.application.service.CoachService;
import com.dtached.payment.api.response.CoachPaymentDashboardResponse;
import com.dtached.player.application.service.PlayerService;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.application.service.TeamRequestService;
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
import com.dtached.team.api.request.SetStaffRoleRequest;
import com.dtached.team.api.request.UpdateTeamRequest;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.api.request.ConfirmJerseyRequest;
import com.dtached.player.api.request.UpdateFootballProfileRequest;
import com.dtached.player.domain.entity.Player;

@RestController
@RequiredArgsConstructor
public class CoachController {

    private final TeamService teamService;
    private final PlayerService playerService;
    private final TeamRequestService teamRequestService;
    private final TeamOnboardingService teamOnboardingService;
    private final CoachMembershipService coachMembershipService;
    private final CoachService coachService;
    private final CoachPaymentDashboardService coachPaymentDashboardService;
    private final CoachEventRegistrationService coachEventRegistrationService;

    // ---- Team management ----
    // Teams are now provisioned by admin, not self-registered by coaches

    @GetMapping("/api/my/team")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<TeamDTO> getMyTeam(Authentication auth) {
        return ResponseEntity.ok(teamService.getMyTeam(auth.getName()));
    }

    /** Multi-team aware: get a specific team by ID (must be staff on it). */
    @GetMapping("/api/my/team/{teamId}")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<TeamDTO> getTeamById(Authentication auth, @PathVariable Long teamId) {
        return ResponseEntity.ok(teamService.getTeamById(auth.getName(), teamId));
    }

    @PutMapping("/api/my/team")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<TeamDTO> updateMyTeam(
            Authentication auth,
            @Valid @RequestBody UpdateTeamRequest request
    ) {
        return ResponseEntity.ok(teamService.updateMyTeam(auth.getName(), request));
    }

    @GetMapping("/api/my/team/payment-summary")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, Object>> getMyTeamPaymentSummary(
            Authentication auth, @RequestParam(required = false) Long teamId) {
        return ResponseEntity.ok(teamService.getMyTeamPaymentSummary(auth.getName(), teamId));
    }

    /**
     * Coach payment dashboard aggregate — payments across every team the caller
     * has staff membership on, plus their PLAYER_CARD_BY_COACH purchases.
     * Issue #825.
     */
    @GetMapping("/api/my/coach/payments/dashboard")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<CoachPaymentDashboardResponse> getMyCoachPaymentDashboard(Authentication auth) {
        return ResponseEntity.ok(coachPaymentDashboardService.buildForEmail(auth.getName()));
    }

    /**
     * Team event-registration list with payment status badges + aggregate summary.
     * Optional {@code paymentStatus} query filter narrows the returned rows; the
     * summary always reflects the full unfiltered set. Issue #846.
     */
    @GetMapping("/api/my/coach/teams/{teamId}/registrations")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<CoachTeamRegistrationsResponse> getTeamRegistrationsWithPayments(
            Authentication auth,
            @PathVariable Long teamId,
            @RequestParam(value = "paymentStatus", required = false) String paymentStatus
    ) {
        return ResponseEntity.ok(
                coachEventRegistrationService.listForTeam(teamId, auth.getName(), paymentStatus));
    }

    @PutMapping("/api/my/team/roster/lock")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> lockRoster(Authentication auth) {
        teamService.lockRoster(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Roster locked"));
    }

    @PostMapping("/api/players/confirm-jersey")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> confirmJersey(
            Authentication auth,
            @Valid @RequestBody ConfirmJerseyRequest request
    ) {
        teamService.confirmJersey(auth.getName(), request.getPlayerId());
        return ResponseEntity.ok(Map.of("message", "Jersey confirmed"));
    }

    // ---- Free agents ----

    @GetMapping("/api/free-agents")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<List<PlayerSummaryDTO>> getFreeAgents(
            @RequestParam(required = false) String position,
            @RequestParam(defaultValue = "false") boolean includeUnverified,
            @RequestParam(required = false) Division division
    ) {
        return ResponseEntity.ok(playerService.getRecruitableFreeAgents(position, includeUnverified, division));
    }

    // ---- Team requests ----

    @PostMapping("/api/team-requests/{playerId}")
    @PreAuthorize("hasRole('COACH')")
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
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Void> releasePlayer(
            Authentication auth,
            @PathVariable Long playerId
    ) {
        playerService.releasePlayer(auth.getName(), playerId);
        return ResponseEntity.noContent().build();
    }

    // ---- Roster unlock ----

    @PutMapping("/api/my/team/roster/unlock")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> unlockRoster(Authentication auth) {
        teamService.unlockRoster(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Roster unlocked"));
    }

    // ---- Coach pending join requests (from invite codes) ----

    @GetMapping("/api/my/team/requests")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<?> getCoachPendingRequests(
            Authentication auth, @RequestParam(required = false) Long teamId) {
        return ResponseEntity.ok(teamRequestService.getCoachPendingRequests(auth.getName(), teamId));
    }

    @PutMapping("/api/my/team/requests/{id}/approve")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> coachApproveRequest(
            Authentication auth,
            @PathVariable Long id
    ) {
        teamRequestService.coachApproveRequest(auth.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Player approved and added to roster"));
    }

    @PutMapping("/api/my/team/requests/{id}/reject")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> coachRejectRequest(
            Authentication auth,
            @PathVariable Long id
    ) {
        teamRequestService.coachRejectRequest(auth.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Join request rejected"));
    }

    // ---- Player football profile editing (permission-split) ----

    @PutMapping("/api/my/team/players/{playerId}/football-profile")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> editPlayerFootballProfile(
            Authentication auth,
            @PathVariable Long playerId,
            @Valid @RequestBody UpdateFootballProfileRequest request
    ) {
        playerService.updateFootballProfile(auth.getName(), playerId, request);
        return ResponseEntity.ok(Map.of("message", "Player football profile updated"));
    }

    // ---- Invite Code Regeneration ----

    @PostMapping("/api/divisions/{divisionId}/regenerate-codes")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<?> regenerateDivisionCodes(@PathVariable Long divisionId, Authentication auth) {
        coachMembershipService.regenerateDivisionInviteCodes(divisionId, auth.getName());
        return ResponseEntity.ok(Map.of("message", "Division invite codes regenerated"));
    }

    // ---- Staff Management (HEAD_COACH only) ----

    @GetMapping("/api/my/team/staff")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<?> getMyTeamStaff(Authentication auth) {
        TeamDTO team = teamService.getMyTeam(auth.getName());
        return ResponseEntity.ok(teamOnboardingService.getTeamStaff(team.getId()));
    }

    @PutMapping("/api/my/team/staff/{staffId}/role")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> changeStaffRole(
            Authentication auth,
            @PathVariable Long staffId,
            @Valid @RequestBody SetStaffRoleRequest request
    ) {
        User requester = coachService.getUserByEmail(auth.getName());
        TeamDTO team = teamService.getMyTeam(auth.getName());
        TeamStaffRole newRole = TeamStaffRole.valueOf(request.getRole());
        teamOnboardingService.changeStaffRole(staffId, newRole, requester, team.getId());
        return ResponseEntity.ok(Map.of("message", "Role updated"));
    }

    @DeleteMapping("/api/my/team/staff/{staffId}")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Void> removeStaff(
            Authentication auth,
            @PathVariable Long staffId
    ) {
        User requester = coachService.getUserByEmail(auth.getName());
        TeamDTO team = teamService.getMyTeam(auth.getName());
        teamOnboardingService.removeStaff(staffId, requester, team.getId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/my/team/staff/{staffId}/promote-head-coach")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> transferHeadCoach(
            Authentication auth,
            @PathVariable Long staffId
    ) {
        User requester = coachService.getUserByEmail(auth.getName());
        TeamDTO team = teamService.getMyTeam(auth.getName());
        teamOnboardingService.transferHeadCoach(staffId, requester, team.getId());
        return ResponseEntity.ok(Map.of("message", "Head Coach role transferred"));
    }

    // ---- My Teams (multi-team support) ----

    @PreAuthorize("hasRole('COACH')")
    @GetMapping("/api/my/teams")
    public ResponseEntity<List<CoachTeamDTO>> getMyTeams(Authentication auth) {
        return ResponseEntity.ok(coachService.getMyTeamsData(auth.getName()));
    }

    // ---- Team Archival (soft-delete) ----

    @PutMapping("/api/my/team/archive")
    @PreAuthorize("hasRole('COACH')")
    public ResponseEntity<Map<String, String>> archiveTeam(Authentication auth) {
        teamService.archiveTeam(auth.getName());
        return ResponseEntity.ok(Map.of("message", "Team archived. Contact admin to restore."));
    }
}
