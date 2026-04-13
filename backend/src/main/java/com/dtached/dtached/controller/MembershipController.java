package com.dtached.dtached.controller;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.AccountType;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.service.MembershipService;
import lombok.RequiredArgsConstructor;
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
    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;

    private final PlayerRepository playerRepository;
    private final PlayerCardRepository playerCardRepository;

    // ─── Account Type ───────────────────────────────────────────

    @PostMapping("/me/account-type")
    public ResponseEntity<?> setAccountType(Authentication auth, @RequestBody Map<String, String> body) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        String type = body.get("accountType");
        AccountType accountType = AccountType.valueOf(type.toUpperCase());
        membershipService.setAccountType(user.getId(), accountType);
        return ResponseEntity.ok(Map.of("message", "Account type set to " + accountType, "accountType", accountType.name()));
    }

    // ─── My Teams ───────────────────────────────────────────────

    @GetMapping("/me/teams")
    public ResponseEntity<?> getMyTeams(Authentication auth) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (user.getAccountType() == AccountType.PLAYER) {
            return ResponseEntity.ok(membershipService.getPlayerTeams(auth.getName()));
        } else if (user.getAccountType() == AccountType.COACH) {
            return ResponseEntity.ok(membershipService.getCoachTeams(auth.getName()));
        }
        return ResponseEntity.ok(List.of());
    }

    // ─── Player Membership ──────────────────────────────────────

    @PostMapping("/membership/player/join")
    public ResponseEntity<?> joinAsPlayer(Authentication auth, @RequestBody Map<String, Object> body) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Long teamId = Long.valueOf(body.get("teamId").toString());
        @SuppressWarnings("unchecked")
        List<Long> divisionIds = body.containsKey("divisionIds")
                ? ((List<Number>) body.get("divisionIds")).stream().map(Number::longValue).toList()
                : List.of();
        Player player = membershipService.joinTeamAsPlayer(user.getId(), teamId, divisionIds);
        return ResponseEntity.ok(Map.of("playerId", player.getId(), "membershipStatus", player.getMembershipStatus()));
    }

    @PostMapping("/membership/player/{playerId}/approve")
    public ResponseEntity<?> approvePlayer(@PathVariable Long playerId, Authentication auth) {
        User approver = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        membershipService.approvePlayerMembership(playerId, approver.getId());
        return ResponseEntity.ok(Map.of("message", "Player membership approved"));
    }

    @PostMapping("/membership/player/{playerId}/reject")
    public ResponseEntity<?> rejectPlayer(@PathVariable Long playerId, Authentication auth) {
        User rejecter = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        membershipService.rejectPlayerMembership(playerId, rejecter.getId());
        return ResponseEntity.ok(Map.of("message", "Player membership rejected"));
    }

    // ─── Coach Membership ───────────────────────────────────────

    @PostMapping("/membership/coach/join")
    public ResponseEntity<?> joinAsCoach(Authentication auth, @RequestBody Map<String, Object> body) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Long teamId = Long.valueOf(body.get("teamId").toString());
        TeamStaffRole role = TeamStaffRole.valueOf(body.getOrDefault("role", "ASSISTANT_COACH").toString());
        @SuppressWarnings("unchecked")
        List<Long> divisionIds = body.containsKey("divisionIds")
                ? ((List<Number>) body.get("divisionIds")).stream().map(Number::longValue).toList()
                : List.of();
        TeamStaff staff = membershipService.joinTeamAsCoach(user.getId(), teamId, role, divisionIds);
        return ResponseEntity.ok(Map.of("teamStaffId", staff.getId(), "status", staff.getStatus()));
    }

    @PostMapping("/membership/coach/{teamStaffId}/approve")
    public ResponseEntity<?> approveCoach(@PathVariable Long teamStaffId, Authentication auth) {
        User approver = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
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
            @RequestBody Map<String, String> body
    ) {
        String name = body.get("name");
        String nameFr = body.get("nameFr");
        if (name == null || name.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Division name is required"));
        }
        TeamDivision div = membershipService.createDivision(teamId, name.trim(), nameFr != null ? nameFr.trim() : null);
        return ResponseEntity.ok(Map.of(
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
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        membershipService.deleteDivision(teamId, divisionId, user.getId());
        return ResponseEntity.ok(Map.of("message", "Division deleted"));
    }

    @GetMapping("/coach/managed-divisions")
    public ResponseEntity<?> getManagedDivisions(Authentication auth, @RequestParam Long teamId) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        var staff = teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("Not staff on this team"));
        return ResponseEntity.ok(membershipService.getManagedDivisions(user.getId(), staff.getId()));
    }

    @SuppressWarnings("unchecked")
    @PutMapping("/coach/managed-divisions")
    public ResponseEntity<?> updateManagedDivisions(Authentication auth, @RequestBody Map<String, Object> body) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Long teamId = Long.valueOf(body.get("teamId").toString());
        List<Long> divisionIds = ((List<Number>) body.getOrDefault("divisionIds", List.of()))
                .stream().map(Number::longValue).toList();
        var staff = teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("Not staff on this team"));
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

    @SuppressWarnings("unchecked")
    @PutMapping("/staff/{staffId}/managed-divisions")
    public ResponseEntity<?> updateStaffManagedDivisions(
            Authentication auth,
            @PathVariable Long staffId,
            @RequestBody Map<String, Object> body
    ) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        List<Long> divisionIds = ((List<Number>) body.getOrDefault("divisionIds", List.of()))
                .stream().map(Number::longValue).toList();
        membershipService.updateManagedDivisions(user.getId(), staffId, divisionIds);
        return ResponseEntity.ok(Map.of("message", "Staff divisions updated"));
    }

    @GetMapping("/staff/{staffId}/managed-divisions")
    public ResponseEntity<?> getStaffManagedDivisions(Authentication auth, @PathVariable Long staffId) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        return ResponseEntity.ok(membershipService.getManagedDivisions(user.getId(), staffId));
    }

    // ─── Player Division Reassignment ────────────────────────────

    @PutMapping("/players/{playerId}/division")
    public ResponseEntity<?> reassignPlayerDivision(
            Authentication auth,
            @PathVariable Long playerId,
            @RequestBody Map<String, Long> body
    ) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Long divisionId = body.get("divisionId");
        if (divisionId == null) throw new IllegalArgumentException("divisionId is required");
        membershipService.reassignPlayerDivision(playerId, divisionId, user.getId());
        return ResponseEntity.ok(Map.of("message", "Player reassigned to division"));
    }

    // ─── Player Card ────────────────────────────────────────────

    @GetMapping("/player/card")
    public ResponseEntity<?> getPlayerCard(Authentication auth, @RequestParam Long teamId) {
        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        Player player = playerRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("Not a member of this team"));
        PlayerCard card = playerCardRepository.findByPlayerId(player.getId())
                .orElseThrow(() -> new RuntimeException("No player card found"));
        return ResponseEntity.ok(Map.of(
                "cardId", card.getId(),
                "cardNumber", card.getCardNumber() != null ? card.getCardNumber() : "",
                "status", card.getStatus(),
                "paymentStatus", card.getPaymentStatus(),
                "teamId", teamId,
                "teamName", player.getTeam().getName(),
                "playerName", player.getFullName()
        ));
    }
}
