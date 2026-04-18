package com.dtached.team.api.controller;

import com.dtached.team.api.response.TeamInviteDTO;
import com.dtached.team.infrastructure.mapper.TeamInviteMapper;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.application.service.InviteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import com.dtached.player.domain.entity.Player;

@RestController
@RequiredArgsConstructor
public class InviteController {

    private final InviteService inviteService;
    private final TeamInviteMapper teamInviteMapper;

    // ─── Public: Invite Info ────────────────────────────────────

    /**
     * Get public info about any invite code (division, team_invite, or static).
     * No auth required — used by the invite redemption page.
     */
    @GetMapping("/api/invites/info/{code}")
    public ResponseEntity<Map<String, Object>> getInviteInfo(@PathVariable String code) {
        return ResponseEntity.ok(inviteService.getInviteInfo(code));
    }

    // ─── Authenticated: Redeem Code ─────────────────────────────

    /**
     * Redeem any invite code. Creates pending membership via MembershipService.
     */
    @PostMapping("/api/invites/{code}/redeem")
    public ResponseEntity<Map<String, Object>> redeemInvite(
            Authentication auth,
            @PathVariable String code
    ) {
        return ResponseEntity.ok(inviteService.redeemInvite(auth.getName(), code));
    }

    /**
     * Backward-compatible: accept invite (GET).
     */
    @GetMapping("/api/invites/{code}/accept")
    public ResponseEntity<Map<String, String>> acceptInvite(
            Authentication auth,
            @PathVariable String code
    ) {
        return ResponseEntity.ok(Map.of("message", inviteService.acceptInvite(auth.getName(), code)));
    }

    // ─── Player: Pending Invites ────────────────────────────────

    /**
     * Get direct invites pending acceptance for the current user.
     * Shows on player/coach dashboard.
     */
    @GetMapping("/api/me/pending-invites")
    public ResponseEntity<List<Map<String, Object>>> getPendingInvites(Authentication auth) {
        return ResponseEntity.ok(inviteService.getPendingInvites(auth.getName()));
    }

    /**
     * Accept a direct invite from the dashboard.
     */
    @PostMapping("/api/invites/{inviteId}/player-accept")
    public ResponseEntity<Map<String, Object>> acceptDirectInvite(
            Authentication auth,
            @PathVariable Long inviteId
    ) {
        return ResponseEntity.ok(inviteService.acceptDirectInvite(auth.getName(), inviteId));
    }

    /**
     * Decline a direct invite from the dashboard.
     */
    @PostMapping("/api/invites/{inviteId}/decline")
    public ResponseEntity<Map<String, String>> declineDirectInvite(
            Authentication auth,
            @PathVariable Long inviteId
    ) {
        inviteService.declineDirectInvite(auth.getName(), inviteId);
        return ResponseEntity.ok(Map.of("message", "Invite declined"));
    }

    // ─── Coach: Send Direct Invite ──────────────────────────────

    /**
     * Coach sends a direct invite to a user by email.
     * The invite appears on the player's dashboard.
     * Body: { email, targetAccountType?, divisionId? }
     */
    @PostMapping("/api/teams/{teamId}/invite")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, Object>> sendDirectInvite(
            Authentication auth,
            @PathVariable Long teamId,
            @RequestBody Map<String, Object> body
    ) {
        String email = body.containsKey("email") && body.get("email") != null
                ? body.get("email").toString() : null;
        String targetAccountType = body.containsKey("targetAccountType")
                ? body.get("targetAccountType").toString() : "PLAYER";
        Long divisionId = body.containsKey("divisionId")
                ? Long.valueOf(body.get("divisionId").toString()) : null;

        TeamInvite invite = inviteService.sendDirectInvite(
                auth.getName(), teamId, divisionId, email, targetAccountType);

        Map<String, Object> response = new java.util.HashMap<>();
        response.put("message", email != null ? "Invite sent to " + email : "Invite code created");
        response.put("inviteId", invite.getId());
        response.put("inviteCode", invite.getInviteCode());
        response.put("status", invite.getStatus());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Coach views all invites for their team.
     */
    @GetMapping("/api/teams/{teamId}/invites")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<List<TeamInviteDTO>> getTeamInvites(
            Authentication auth,
            @PathVariable Long teamId
    ) {
        return ResponseEntity.ok(teamInviteMapper.toDTOList(inviteService.getTeamInvites(auth.getName(), teamId)));
    }

    /**
     * Coach revokes a pending invite.
     */
    @PutMapping("/api/teams/{teamId}/invites/{inviteId}/revoke")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, String>> revokeInvite(
            Authentication auth,
            @PathVariable Long teamId,
            @PathVariable Long inviteId
    ) {
        inviteService.revokeInvite(auth.getName(), teamId, inviteId);
        return ResponseEntity.ok(Map.of("message", "Invite revoked"));
    }
}
