package com.dtached.team.api.controller;

import com.dtached.team.api.response.PendingMembershipDTO;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.api.request.CreateDivisionRequest;
import com.dtached.team.api.request.SetAccountTypeRequest;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.application.service.TeamDivisionAssignmentService;
import com.dtached.auth.application.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.api.request.JoinTeamCoachRequest;
import com.dtached.team.api.request.JoinTeamPlayerRequest;
import com.dtached.team.api.request.UpdateManagedDivisionsRequest;
import com.dtached.team.api.request.UpdateStaffDivisionsRequest;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.player.api.request.ReassignPlayerDivisionRequest;
import com.dtached.player.domain.entity.Player;

@RestController
@RequestMapping("/api")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class MembershipController {

    private final UserService userService;
    private final PlayerMembershipService playerMembershipService;
    private final CoachMembershipService coachMembershipService;
    private final TeamDivisionAssignmentService teamDivisionAssignmentService;

    // ─── Account Type ───────────────────────────────────────────

    @PostMapping("/me/account-type")
    public ResponseEntity<?> setAccountType(Authentication auth, @Valid @RequestBody SetAccountTypeRequest request) {
        User user = userService.findByEmail(auth.getName());
        AccountType accountType = AccountType.valueOf(request.getAccountType().toUpperCase());
        userService.setAccountType(user.getId(), accountType);
        return ResponseEntity.ok(Map.of("message", "Account type set to " + accountType, "accountType", accountType.name()));
    }

    // ─── My Teams ───────────────────────────────────────────────

    @GetMapping("/me/teams")
    public ResponseEntity<?> getMyTeams(Authentication auth) {
        User user = userService.findByEmail(auth.getName());
        if (user.getAccountType() == AccountType.PLAYER) {
            return ResponseEntity.ok(playerMembershipService.getPlayerTeams(auth.getName()));
        } else if (user.getAccountType() == AccountType.COACH) {
            return ResponseEntity.ok(coachMembershipService.getCoachTeams(auth.getName()));
        }
        return ResponseEntity.ok(List.of());
    }

    // ─── Player Membership ──────────────────────────────────────

    @GetMapping("/membership/teams/{teamId}/pending")
    public ResponseEntity<List<PendingMembershipDTO>> pendingMemberships(@PathVariable Long teamId, Authentication auth) {
        return ResponseEntity.ok(coachMembershipService.pendingMemberships(userService.findByEmail(auth.getName()), teamId));
    }

    @PostMapping("/membership/player/join")
    public ResponseEntity<?> joinAsPlayer(Authentication auth, @Valid @RequestBody JoinTeamPlayerRequest request) {
        User user = userService.findByEmail(auth.getName());
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        Player player = playerMembershipService.joinTeamAsPlayer(user.getId(), request.getTeamId(), divisionIds);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("playerId", player.getId(), "membershipStatus", player.getMembershipStatus()));
    }

    @PostMapping("/membership/player/{playerId}/approve")
    public ResponseEntity<?> approvePlayer(@PathVariable Long playerId, Authentication auth) {
        User approver = userService.findByEmail(auth.getName());
        playerMembershipService.approvePlayerMembership(playerId, approver.getId());
        return ResponseEntity.ok(Map.of("message", "Player membership approved"));
    }

    @PostMapping("/membership/player/{playerId}/reject")
    public ResponseEntity<?> rejectPlayer(@PathVariable Long playerId, Authentication auth) {
        User rejecter = userService.findByEmail(auth.getName());
        playerMembershipService.rejectPlayerMembership(playerId, rejecter.getId());
        return ResponseEntity.ok(Map.of("message", "Player membership rejected"));
    }

    // ─── Coach Membership ───────────────────────────────────────

    @PostMapping("/membership/coach/join")
    public ResponseEntity<?> joinAsCoach(Authentication auth, @Valid @RequestBody JoinTeamCoachRequest request) {
        User user = userService.findByEmail(auth.getName());
        TeamStaffRole role = TeamStaffRole.valueOf(
                request.getRole() != null ? request.getRole() : "ASSISTANT_COACH");
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        TeamStaff staff = coachMembershipService.joinTeamAsCoach(user.getId(), request.getTeamId(), role, divisionIds);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("teamStaffId", staff.getId(), "status", staff.getStatus()));
    }

    @PostMapping("/membership/coach/{teamStaffId}/reject")
    public ResponseEntity<Void> rejectCoach(@PathVariable Long teamStaffId, Authentication auth) {
        coachMembershipService.rejectCoachMembership(teamStaffId, userService.findByEmail(auth.getName()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/membership/coach/{teamStaffId}/approve")
    public ResponseEntity<?> approveCoach(@PathVariable Long teamStaffId, Authentication auth) {
        User approver = userService.findByEmail(auth.getName());
        coachMembershipService.approveCoachMembership(teamStaffId, approver.getId());
        return ResponseEntity.ok(Map.of("message", "Coach membership approved"));
    }

    // ─── Divisions ──────────────────────────────────────────────

    @GetMapping("/teams/{teamId}/divisions")
    public ResponseEntity<?> getTeamDivisions(@PathVariable Long teamId) {
        return ResponseEntity.ok(teamDivisionAssignmentService.getTeamDivisions(teamId));
    }

    @PostMapping("/teams/{teamId}/divisions")
    public ResponseEntity<?> createDivision(
            Authentication auth,
            @PathVariable Long teamId,
            @Valid @RequestBody CreateDivisionRequest request
    ) {
        String nameFr = request.getNameFr() != null ? request.getNameFr().trim() : null;
        TeamDivision div = teamDivisionAssignmentService.createDivision(teamId, request.getName().trim(), nameFr);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", div.getId(),
                "name", div.getName(),
                "nameFr", div.getNameFr() != null ? div.getNameFr() : "",
                "playerInviteCode", div.getPlayerInviteCode(),
                "coachInviteCode", div.getCoachInviteCode(),
                "status", div.getStatus()
        ));
    }

    @DeleteMapping("/teams/{teamId}/divisions/{divisionId}")
    public ResponseEntity<?> deleteDivision(
            Authentication auth,
            @PathVariable Long teamId,
            @PathVariable Long divisionId
    ) {
        User user = userService.findByEmail(auth.getName());
        teamDivisionAssignmentService.deleteDivision(teamId, divisionId, user.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/coach/managed-divisions")
    public ResponseEntity<?> getManagedDivisions(Authentication auth, @RequestParam Long teamId) {
        User user = userService.findByEmail(auth.getName());
        TeamStaff staff = coachMembershipService.getTeamStaffByUserIdAndTeamId(user.getId(), teamId);
        return ResponseEntity.ok(coachMembershipService.getManagedDivisions(user.getId(), staff.getId()));
    }

    @PutMapping("/coach/managed-divisions")
    public ResponseEntity<?> updateManagedDivisions(Authentication auth, @Valid @RequestBody UpdateManagedDivisionsRequest request) {
        User user = userService.findByEmail(auth.getName());
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        TeamStaff staff = coachMembershipService.getTeamStaffByUserIdAndTeamId(user.getId(), request.getTeamId());
        var updated = coachMembershipService.updateManagedDivisions(user.getId(), staff.getId(), divisionIds);
        return ResponseEntity.ok(updated.stream()
                .map(d -> Map.of("id", d.getId(), "name", d.getName()))
                .toList());
    }

    @GetMapping("/divisions/{divisionId}/players")
    public ResponseEntity<?> getPlayersInDivision(@PathVariable Long divisionId) {
        return ResponseEntity.ok(teamDivisionAssignmentService.getPlayersInDivision(divisionId));
    }

    @GetMapping("/divisions/{divisionId}/coaches")
    public ResponseEntity<?> getCoachesForDivision(@PathVariable Long divisionId) {
        return ResponseEntity.ok(coachMembershipService.getCoachesForDivision(divisionId));
    }

    @PutMapping("/staff/{staffId}/managed-divisions")
    public ResponseEntity<?> updateStaffManagedDivisions(
            Authentication auth,
            @PathVariable Long staffId,
            @Valid @RequestBody UpdateStaffDivisionsRequest request
    ) {
        User user = userService.findByEmail(auth.getName());
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        coachMembershipService.updateManagedDivisions(user.getId(), staffId, divisionIds);
        return ResponseEntity.ok(Map.of("message", "Staff divisions updated"));
    }

    @GetMapping("/staff/{staffId}/managed-divisions")
    public ResponseEntity<?> getStaffManagedDivisions(Authentication auth, @PathVariable Long staffId) {
        User user = userService.findByEmail(auth.getName());
        return ResponseEntity.ok(coachMembershipService.getManagedDivisions(user.getId(), staffId).stream()
                .map(d -> Map.of("id", d.getId(), "name", d.getName()))
                .toList());
    }

    // ─── Player Division Reassignment ────────────────────────────

    @PutMapping("/players/{playerId}/division")
    public ResponseEntity<?> reassignPlayerDivision(
            Authentication auth,
            @PathVariable Long playerId,
            @Valid @RequestBody ReassignPlayerDivisionRequest request
    ) {
        User user = userService.findByEmail(auth.getName());
        teamDivisionAssignmentService.reassignPlayerDivision(playerId, request.getDivisionId(), user.getId());
        return ResponseEntity.ok(Map.of("message", "Player reassigned to division"));
    }

    // ─── Player Card ────────────────────────────────────────────

    @GetMapping("/player/card")
    public ResponseEntity<?> getPlayerCard(Authentication auth, @RequestParam Long teamId) {
        return ResponseEntity.ok(playerMembershipService.getPlayerCardData(auth.getName(), teamId));
    }
}
