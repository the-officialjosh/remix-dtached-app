package com.dtached.controller;

import com.dtached.dto.request.*;
import com.dtached.model.*;
import com.dtached.model.enums.AccountType;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.service.MembershipService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipService membershipService;

    // ─── Account Type ───────────────────────────────────────────

    @PostMapping("/me/account-type")
    public ResponseEntity<?> setAccountType(Authentication auth, @Valid @RequestBody SetAccountTypeRequest request) {
        User user = membershipService.getUserByEmail(auth.getName());
        AccountType accountType = AccountType.valueOf(request.getAccountType().toUpperCase());
        membershipService.setAccountType(user.getId(), accountType);
        return ResponseEntity.ok(Map.of("message", "Account type set to " + accountType, "accountType", accountType.name()));
    }

    // ─── My Teams ───────────────────────────────────────────────

    @GetMapping("/me/teams")
    public ResponseEntity<?> getMyTeams(Authentication auth) {
        User user = membershipService.getUserByEmail(auth.getName());
        if (user.getAccountType() == AccountType.PLAYER) {
            return ResponseEntity.ok(membershipService.getPlayerTeams(auth.getName()));
        } else if (user.getAccountType() == AccountType.COACH) {
            return ResponseEntity.ok(membershipService.getCoachTeams(auth.getName()));
        }
        return ResponseEntity.ok(List.of());
    }

    // ─── Player Membership ──────────────────────────────────────

    @PostMapping("/membership/player/join")
    public ResponseEntity<?> joinAsPlayer(Authentication auth, @Valid @RequestBody JoinTeamPlayerRequest request) {
        User user = membershipService.getUserByEmail(auth.getName());
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        Player player = membershipService.joinTeamAsPlayer(user.getId(), request.getTeamId(), divisionIds);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("playerId", player.getId(), "membershipStatus", player.getMembershipStatus()));
    }

    @PostMapping("/membership/player/{playerId}/approve")
    public ResponseEntity<?> approvePlayer(@PathVariable Long playerId, Authentication auth) {
        User approver = membershipService.getUserByEmail(auth.getName());
        membershipService.approvePlayerMembership(playerId, approver.getId());
        return ResponseEntity.ok(Map.of("message", "Player membership approved"));
    }

    @PostMapping("/membership/player/{playerId}/reject")
    public ResponseEntity<?> rejectPlayer(@PathVariable Long playerId, Authentication auth) {
        User rejecter = membershipService.getUserByEmail(auth.getName());
        membershipService.rejectPlayerMembership(playerId, rejecter.getId());
        return ResponseEntity.ok(Map.of("message", "Player membership rejected"));
    }

    // ─── Coach Membership ───────────────────────────────────────

    @PostMapping("/membership/coach/join")
    public ResponseEntity<?> joinAsCoach(Authentication auth, @Valid @RequestBody JoinTeamCoachRequest request) {
        User user = membershipService.getUserByEmail(auth.getName());
        TeamStaffRole role = TeamStaffRole.valueOf(
                request.getRole() != null ? request.getRole() : "ASSISTANT_COACH");
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        TeamStaff staff = membershipService.joinTeamAsCoach(user.getId(), request.getTeamId(), role, divisionIds);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("teamStaffId", staff.getId(), "status", staff.getStatus()));
    }

    @PostMapping("/membership/coach/{teamStaffId}/approve")
    public ResponseEntity<?> approveCoach(@PathVariable Long teamStaffId, Authentication auth) {
        User approver = membershipService.getUserByEmail(auth.getName());
        membershipService.approveCoachMembership(teamStaffId, approver.getId());
        return ResponseEntity.ok(Map.of("message", "Coach membership approved"));
    }

    // ─── Divisions ──────────────────────────────────────────────

    @GetMapping("/teams/{teamId}/divisions")
    public ResponseEntity<?> getTeamDivisions(@PathVariable Long teamId) {
        return ResponseEntity.ok(membershipService.getTeamDivisions(teamId));
    }

    @PostMapping("/teams/{teamId}/divisions")
    public ResponseEntity<?> createDivision(
            Authentication auth,
            @PathVariable Long teamId,
            @Valid @RequestBody CreateDivisionRequest request
    ) {
        String nameFr = request.getNameFr() != null ? request.getNameFr().trim() : null;
        TeamDivision div = membershipService.createDivision(teamId, request.getName().trim(), nameFr);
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
        User user = membershipService.getUserByEmail(auth.getName());
        membershipService.deleteDivision(teamId, divisionId, user.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/coach/managed-divisions")
    public ResponseEntity<?> getManagedDivisions(Authentication auth, @RequestParam Long teamId) {
        User user = membershipService.getUserByEmail(auth.getName());
        TeamStaff staff = membershipService.getTeamStaffByUserIdAndTeamId(user.getId(), teamId);
        return ResponseEntity.ok(membershipService.getManagedDivisions(user.getId(), staff.getId()));
    }

    @PutMapping("/coach/managed-divisions")
    public ResponseEntity<?> updateManagedDivisions(Authentication auth, @Valid @RequestBody UpdateManagedDivisionsRequest request) {
        User user = membershipService.getUserByEmail(auth.getName());
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        TeamStaff staff = membershipService.getTeamStaffByUserIdAndTeamId(user.getId(), request.getTeamId());
        var updated = membershipService.updateManagedDivisions(user.getId(), staff.getId(), divisionIds);
        return ResponseEntity.ok(updated.stream()
                .map(d -> Map.of("id", d.getId(), "name", d.getName()))
                .toList());
    }

    @GetMapping("/divisions/{divisionId}/players")
    public ResponseEntity<?> getPlayersInDivision(@PathVariable Long divisionId) {
        return ResponseEntity.ok(membershipService.getPlayersInDivision(divisionId));
    }

    @GetMapping("/divisions/{divisionId}/coaches")
    public ResponseEntity<?> getCoachesForDivision(@PathVariable Long divisionId) {
        return ResponseEntity.ok(membershipService.getCoachesForDivision(divisionId));
    }

    @PutMapping("/staff/{staffId}/managed-divisions")
    public ResponseEntity<?> updateStaffManagedDivisions(
            Authentication auth,
            @PathVariable Long staffId,
            @Valid @RequestBody UpdateStaffDivisionsRequest request
    ) {
        User user = membershipService.getUserByEmail(auth.getName());
        List<Long> divisionIds = request.getDivisionIds() != null ? request.getDivisionIds() : List.of();
        membershipService.updateManagedDivisions(user.getId(), staffId, divisionIds);
        return ResponseEntity.ok(Map.of("message", "Staff divisions updated"));
    }

    @GetMapping("/staff/{staffId}/managed-divisions")
    public ResponseEntity<?> getStaffManagedDivisions(Authentication auth, @PathVariable Long staffId) {
        User user = membershipService.getUserByEmail(auth.getName());
        return ResponseEntity.ok(membershipService.getManagedDivisions(user.getId(), staffId));
    }

    // ─── Player Division Reassignment ────────────────────────────

    @PutMapping("/players/{playerId}/division")
    public ResponseEntity<?> reassignPlayerDivision(
            Authentication auth,
            @PathVariable Long playerId,
            @Valid @RequestBody ReassignPlayerDivisionRequest request
    ) {
        User user = membershipService.getUserByEmail(auth.getName());
        membershipService.reassignPlayerDivision(playerId, request.getDivisionId(), user.getId());
        return ResponseEntity.ok(Map.of("message", "Player reassigned to division"));
    }

    // ─── Player Card ────────────────────────────────────────────

    @GetMapping("/player/card")
    public ResponseEntity<?> getPlayerCard(Authentication auth, @RequestParam Long teamId) {
        return ResponseEntity.ok(membershipService.getPlayerCardData(auth.getName(), teamId));
    }
}
