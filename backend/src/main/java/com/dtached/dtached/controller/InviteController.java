package com.dtached.dtached.controller;

import com.dtached.dtached.model.TeamInvite;
import com.dtached.dtached.service.InviteService;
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
public class InviteController {

    private final InviteService inviteService;

    /**
     * Coach creates a division-aware invite for their team.
     * Body: { email?, targetAccountType?, targetRole?, divisionIds? }
     */
    @PostMapping("/api/teams/{teamId}/invite")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<Map<String, Object>> createInvite(
            Authentication auth,
            @PathVariable Long teamId,
            @RequestBody Map<String, Object> body
    ) {
        String email = body.containsKey("email") ? body.get("email").toString() : null;
        String targetAccountType = body.containsKey("targetAccountType")
                ? body.get("targetAccountType").toString() : "PLAYER";
        String targetRole = body.containsKey("targetRole")
                ? body.get("targetRole").toString() : null;

        @SuppressWarnings("unchecked")
        List<Long> divisionIds = body.containsKey("divisionIds")
                ? ((List<Number>) body.get("divisionIds")).stream().map(Number::longValue).toList()
                : List.of();

        TeamInvite invite = inviteService.createInvite(
                auth.getName(), teamId, email, targetAccountType, targetRole, divisionIds);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Invite created",
                "inviteCode", invite.getInviteCode(),
                "targetAccountType", invite.getTargetAccountType() != null ? invite.getTargetAccountType() : "PLAYER",
                "maxUses", invite.getMaxUses() != null ? invite.getMaxUses() : 50
        ));
    }

    /**
     * Public: get info about an invite code before redeeming.
     * Returns team name, divisions, target account type. No auth required.
     */
    @GetMapping("/api/invites/info/{code}")
    public ResponseEntity<Map<String, Object>> getInviteInfo(@PathVariable String code) {
        return ResponseEntity.ok(inviteService.getInviteInfo(code));
    }

    /**
     * Redeem an invite code. Creates pending membership via MembershipService.
     */
    @PostMapping("/api/invites/{code}/redeem")
    public ResponseEntity<Map<String, Object>> redeemInvite(
            Authentication auth,
            @PathVariable String code
    ) {
        Map<String, Object> result = inviteService.redeemInvite(auth.getName(), code);
        return ResponseEntity.ok(result);
    }

    /**
     * Backward-compatible: player accepts invite (GET).
     */
    @GetMapping("/api/invites/{code}/accept")
    public ResponseEntity<Map<String, String>> acceptInvite(
            Authentication auth,
            @PathVariable String code
    ) {
        String message = inviteService.acceptInvite(auth.getName(), code);
        return ResponseEntity.ok(Map.of("message", message));
    }

    /**
     * Coach views all invites for their team.
     */
    @GetMapping("/api/teams/{teamId}/invites")
    @PreAuthorize("hasAnyRole('COACH', 'TEAM_MANAGER')")
    public ResponseEntity<List<TeamInvite>> getTeamInvites(
            Authentication auth,
            @PathVariable Long teamId
    ) {
        return ResponseEntity.ok(inviteService.getTeamInvites(auth.getName(), teamId));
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
