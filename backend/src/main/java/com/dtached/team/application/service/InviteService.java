package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.InviteRedemptionRepository;
import com.dtached.team.infrastructure.repository.TeamInviteRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.TeamStaffRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.DirectInviteService;
import com.dtached.team.application.service.DivisionInviteService;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.application.service.TeamDivisionAssignmentService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamInvite;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.InviteRedemptionRepository;
import com.dtached.team.infrastructure.repository.TeamInviteRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.player.domain.entity.Player;

/**
 * Facade that coordinates invite operations across all three invite mechanisms:
 *
 * <ol>
 *   <li><b>Division codes</b> — delegated to {@link DivisionInviteService}</li>
 *   <li><b>Direct invites</b> — delegated to {@link DirectInviteService}</li>
 *   <li><b>Team-invite codes</b> (TeamInvite table, shareable) — handled here</li>
 * </ol>
 *
 * <p>Controllers inject this class for the public/redeem API surface. Coach and
 * player dashboard operations inject {@link DirectInviteService} directly.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InviteService {

    private final DivisionInviteService divisionInviteService;
    private final DirectInviteService directInviteService;

    private final TeamInviteRepository teamInviteRepository;
    private final InviteRedemptionRepository inviteRedemptionRepository;
    private final TeamRepository teamRepository;
    private final UserService userService;
    private final PlayerMembershipService playerMembershipService;
    private final CoachMembershipService coachMembershipService;
    private final TeamDivisionAssignmentService teamDivisionAssignmentService;

    // ─── Public: Invite Info ─────────────────────────────────────

    /**
     * Get public info about any invite code (division code, team_invite, or static team code).
     */
    public Map<String, Object> getInviteInfo(String code) {
        String upperCode = code.toUpperCase().trim();

        // 1. Try division codes
        Optional<Map<String, Object>> divisionInfo = divisionInviteService.getInviteInfo(upperCode);
        if (divisionInfo.isPresent()) {
            return divisionInfo.get();
        }

        // 2. Try dynamic team invite (team_invites table)
        TeamInvite invite = teamInviteRepository.findByInviteCode(upperCode).orElse(null);
        if (invite != null) {
            Map<String, Object> info = new HashMap<>();
            info.put("teamName", invite.getTeam().getName());
            info.put("teamId", invite.getTeam().getId());
            info.put("targetAccountType", invite.getTargetAccountType() != null ? invite.getTargetAccountType() : "PLAYER");
            info.put("targetRole", invite.getTargetRole());
            info.put("isActive", "ACTIVE".equals(invite.getStatus()) || "PENDING".equals(invite.getStatus()));
            info.put("inviteType", "TEAM_INVITE");

            List<Long> divisionIds = parseDivisionIds(invite);
            if (!divisionIds.isEmpty()) {
                List<Map<String, Object>> divisions = teamDivisionAssignmentService.getTeamDivisions(invite.getTeam().getId())
                        .stream()
                        .filter(d -> divisionIds.contains(d.getId()))
                        .map(d -> Map.<String, Object>of("id", d.getId(), "name", d.getName()))
                        .collect(Collectors.toList());
                info.put("divisions", divisions);
            } else {
                info.put("divisions", List.of());
            }
            return info;
        }

        throw new RuntimeException("Invalid invite code");
    }

    // ─── Redeem Any Code ─────────────────────────────────────────

    /**
     * User redeems an invite code (division code, team_invite, or static team code).
     * Routes through MembershipService for proper pending membership.
     */
    @Transactional
    public Map<String, Object> redeemInvite(String userEmail, String code) {
        String upperCode = code.toUpperCase().trim();

        // 1. Try division codes (player or coach)
        Optional<Map<String, Object>> divisionResult = divisionInviteService.redeemInvite(userEmail, upperCode);
        if (divisionResult.isPresent()) {
            return divisionResult.get();
        }

        // 2. Try dynamic team invite
        User user = userService.findByEmail(userEmail);

        TeamInvite invite = teamInviteRepository.findByInviteCode(upperCode).orElse(null);
        if (invite != null) {
            validateTeamInvite(invite, user);
            String targetAccountType = invite.getTargetAccountType() != null ? invite.getTargetAccountType() : "PLAYER";
            validateAccountType(user, targetAccountType);
            List<Long> divisionIds = parseDivisionIds(invite);

            Map<String, Object> result;
            if (targetAccountType.equalsIgnoreCase("COACH")) {
                String targetRole = invite.getTargetRole() != null ? invite.getTargetRole() : "ASSISTANT_COACH";
                TeamStaff staff = coachMembershipService.joinTeamAsCoach(
                        user.getId(), invite.getTeam().getId(), TeamStaffRole.valueOf(targetRole), divisionIds);
                result = buildResult(invite.getTeam(), "COACH", staff.getStatus(),
                        Map.of("teamStaffId", staff.getId()));
            } else {
                Player player = playerMembershipService.joinTeamAsPlayer(
                        user.getId(), invite.getTeam().getId(), divisionIds);
                result = buildResult(invite.getTeam(), "PLAYER", player.getMembershipStatus(),
                        Map.of("playerId", player.getId()));
            }

            directInviteService.recordRedemption(invite, user);
            return result;
        }

        throw new RuntimeException("Invalid invite code");
    }

    /**
     * Backward-compatible acceptInvite.
     */
    @Transactional
    public String acceptInvite(String playerEmail, String code) {
        Map<String, Object> result = redeemInvite(playerEmail, code);
        return (String) result.get("message");
    }

    // ─── Delegation: Direct Invite operations ────────────────────

    @Transactional
    public TeamInvite sendDirectInvite(String coachEmail, Long teamId, Long divisionId,
                                       String targetEmail, String targetAccountType) {
        return directInviteService.sendDirectInvite(coachEmail, teamId, divisionId, targetEmail, targetAccountType);
    }

    @Transactional
    public TeamInvite sendInvite(String coachEmail, Long teamId, String playerEmail) {
        return directInviteService.sendInvite(coachEmail, teamId, playerEmail);
    }

    @Transactional
    public Map<String, Object> acceptDirectInvite(String userEmail, Long inviteId) {
        return directInviteService.acceptDirectInvite(userEmail, inviteId);
    }

    @Transactional
    public void declineDirectInvite(String userEmail, Long inviteId) {
        directInviteService.declineDirectInvite(userEmail, inviteId);
    }

    public List<Map<String, Object>> getPendingInvites(String userEmail) {
        return directInviteService.getPendingInvites(userEmail);
    }

    public List<TeamInvite> getTeamInvites(String coachEmail, Long teamId) {
        return directInviteService.getTeamInvites(coachEmail, teamId);
    }

    @Transactional
    public void revokeInvite(String coachEmail, Long teamId, Long inviteId) {
        directInviteService.revokeInvite(coachEmail, teamId, inviteId);
    }

    // ─── Helpers ─────────────────────────────────────────────────

    private void validateAccountType(User user, String targetAccountType) {
        if (user.getAccountType() == null) return;
        if (targetAccountType.equalsIgnoreCase("PLAYER") && user.getAccountType() != AccountType.PLAYER) {
            throw new IllegalStateException("This invite is for player accounts only.");
        }
        if (targetAccountType.equalsIgnoreCase("COACH") && user.getAccountType() != AccountType.COACH) {
            throw new IllegalStateException("This invite is for coach accounts only.");
        }
    }

    private void validateTeamInvite(TeamInvite invite, User user) {
        String status = invite.getStatus();
        if ("EXHAUSTED".equals(status) || "REVOKED".equals(status) || "USED".equals(status)) {
            throw new IllegalStateException("This invite is no longer valid (status: " + status.toLowerCase() + ")");
        }
        if (invite.getExpiresAt() != null && invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            invite.setStatus("EXPIRED");
            teamInviteRepository.save(invite);
            throw new IllegalStateException("This invite has expired");
        }
        if (invite.getMaxUses() != null && invite.getUseCount() >= invite.getMaxUses()) {
            invite.setStatus("EXHAUSTED");
            teamInviteRepository.save(invite);
            throw new IllegalStateException("This invite has reached its maximum number of uses");
        }
        if (invite.getEmail() != null && !invite.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new IllegalStateException("This invite is not for your email");
        }
    }

    private List<Long> parseDivisionIds(TeamInvite invite) {
        if (invite == null || invite.getAllowedDivisionIds() == null || invite.getAllowedDivisionIds().isBlank()) {
            return List.of();
        }
        return Arrays.stream(invite.getAllowedDivisionIds().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::parseLong)
                .collect(Collectors.toList());
    }

    private Map<String, Object> buildResult(Team team, String type, String status, Map<String, Object> extras) {
        Map<String, Object> result = new HashMap<>();
        result.put("teamName", team.getName());
        result.put("teamId", team.getId());
        result.put("type", type);
        result.put("status", status);
        result.put("message", "Request submitted for " + team.getName() + ". Awaiting coach approval.");
        result.putAll(extras);
        return result;
    }
}
