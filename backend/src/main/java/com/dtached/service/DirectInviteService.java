package com.dtached.service;

import com.dtached.model.*;
import com.dtached.model.enums.AccountType;
import com.dtached.model.enums.TeamStaffRole;
import com.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Handles direct email-based invites from coaches to players/staff.
 *
 * <p>A coach creates a {@link TeamInvite} linked to a target email address.
 * The invite appears on the recipient's dashboard; no email is dispatched.
 * Redemption creates a pending membership via {@link MembershipService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DirectInviteService {

    private final TeamInviteRepository teamInviteRepository;
    private final InviteRedemptionRepository inviteRedemptionRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final UserRepository userRepository;
    private final MembershipService membershipService;

    /**
     * Coach sends a direct invite to a user by email.
     * The invite appears on the player/coach's dashboard — no email sent.
     *
     * @return the created {@link TeamInvite}
     * @throws RuntimeException      if the coach is not staff on the given team
     * @throws IllegalStateException if the team is not approved
     */
    @Transactional
    public TeamInvite sendDirectInvite(String coachEmail, Long teamId, Long divisionId,
                                       String targetEmail, String targetAccountType) {
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TeamStaff staff = teamStaffRepository.findByUserId(coach.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        Team team = staff.getTeam();
        if (!"APPROVED".equals(team.getStatus())) {
            throw new IllegalStateException("Team must be approved before sending invites");
        }

        String normalizedEmail = null;
        if (targetEmail != null && !targetEmail.isBlank()) {
            normalizedEmail = targetEmail.trim().toLowerCase();
            User targetUser = userRepository.findByEmail(normalizedEmail).orElse(null);
            if (targetUser != null && targetUser.getAccountType() != null) {
                if (targetAccountType.equalsIgnoreCase("PLAYER") && targetUser.getAccountType() != AccountType.PLAYER) {
                    throw new IllegalStateException("That user has a coach account, not a player account.");
                }
                if (targetAccountType.equalsIgnoreCase("COACH") && targetUser.getAccountType() != AccountType.COACH) {
                    throw new IllegalStateException("That user has a player account, not a coach account.");
                }
            }
        }

        String code = "DIR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String allowedDivisionIds = divisionId != null ? String.valueOf(divisionId) : null;

        TeamInvite invite = teamInviteRepository.save(TeamInvite.builder()
                .team(team)
                .inviteCode(code)
                .email(normalizedEmail)
                .status("PENDING_ACCEPTANCE")
                .targetAccountType(targetAccountType != null ? targetAccountType.toUpperCase() : "PLAYER")
                .allowedDivisionIds(allowedDivisionIds)
                .maxUses(1)
                .createdBy(coach)
                .build());

        log.info("[INVITE] Direct invite: code={}, team={}, to={}, type={}, division={}",
                code, team.getName(), normalizedEmail, targetAccountType, divisionId);

        return invite;
    }

    /**
     * Backward-compatible sendInvite (delegates to sendDirectInvite with PLAYER defaults).
     */
    @Transactional
    public TeamInvite sendInvite(String coachEmail, Long teamId, String playerEmail) {
        return sendDirectInvite(coachEmail, teamId, null, playerEmail, "PLAYER");
    }

    /**
     * Player accepts a direct invite from their dashboard.
     * Routes through MembershipService to create a pending membership.
     */
    @Transactional
    public Map<String, Object> acceptDirectInvite(String userEmail, Long inviteId) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TeamInvite invite = teamInviteRepository.findById(inviteId)
                .orElseThrow(() -> new RuntimeException("Invite not found"));

        if (!"PENDING_ACCEPTANCE".equals(invite.getStatus())) {
            throw new IllegalStateException("This invite is not pending acceptance");
        }

        if (invite.getEmail() != null && !invite.getEmail().equalsIgnoreCase(userEmail)) {
            throw new IllegalStateException("This invite is not for you");
        }

        String targetAccountType = invite.getTargetAccountType() != null ? invite.getTargetAccountType() : "PLAYER";
        validateAccountType(user, targetAccountType);
        List<Long> divisionIds = parseDivisionIds(invite);

        Map<String, Object> result;
        if (targetAccountType.equalsIgnoreCase("COACH")) {
            String role = invite.getTargetRole() != null ? invite.getTargetRole() : "ASSISTANT_COACH";
            TeamStaff joinedStaff = membershipService.joinTeamAsCoach(
                    user.getId(), invite.getTeam().getId(), TeamStaffRole.valueOf(role), divisionIds);
            result = buildResult(invite.getTeam(), "COACH", joinedStaff.getStatus(),
                    Map.of("teamStaffId", joinedStaff.getId()));
        } else {
            Player player = membershipService.joinTeamAsPlayer(
                    user.getId(), invite.getTeam().getId(), divisionIds);
            result = buildResult(invite.getTeam(), "PLAYER", player.getMembershipStatus(),
                    Map.of("playerId", player.getId()));
        }

        invite.setStatus("ACCEPTED");
        teamInviteRepository.save(invite);

        recordRedemption(invite, user);

        log.info("[INVITE] Direct invite accepted: id={}, user={}", inviteId, userEmail);
        return result;
    }

    /**
     * Player declines a direct invite from their dashboard.
     */
    @Transactional
    public void declineDirectInvite(String userEmail, Long inviteId) {
        TeamInvite invite = teamInviteRepository.findById(inviteId)
                .orElseThrow(() -> new RuntimeException("Invite not found"));

        if (invite.getEmail() != null && !invite.getEmail().equalsIgnoreCase(userEmail)) {
            throw new IllegalStateException("This invite is not for you");
        }

        invite.setStatus("DECLINED");
        teamInviteRepository.save(invite);
        log.info("[INVITE] Direct invite declined: id={}, user={}", inviteId, userEmail);
    }

    /**
     * Get pending direct invites for a user (shown on their dashboard).
     */
    public List<Map<String, Object>> getPendingInvites(String userEmail) {
        List<TeamInvite> invites = teamInviteRepository.findByEmail(userEmail.trim().toLowerCase());
        return invites.stream()
                .filter(i -> "PENDING_ACCEPTANCE".equals(i.getStatus()))
                .map(i -> {
                    Map<String, Object> info = new HashMap<>();
                    info.put("inviteId", i.getId());
                    info.put("teamName", i.getTeam().getName());
                    info.put("teamId", i.getTeam().getId());
                    info.put("targetAccountType", i.getTargetAccountType());
                    info.put("createdAt", i.getCreatedAt().toString());
                    info.put("invitedBy", i.getCreatedBy() != null
                            ? i.getCreatedBy().getFirstName() + " " + i.getCreatedBy().getLastName()
                            : "Team Staff");

                    List<Long> divIds = parseDivisionIds(i);
                    if (!divIds.isEmpty()) {
                        List<String> divNames = divIds.stream()
                                .map(id -> teamDivisionRepository.findById(id)
                                        .map(TeamDivision::getName).orElse("Unknown"))
                                .collect(Collectors.toList());
                        info.put("divisions", divNames);
                    } else {
                        info.put("divisions", List.of());
                    }
                    return info;
                })
                .collect(Collectors.toList());
    }

    /**
     * Coach views all invites for their team.
     */
    public List<TeamInvite> getTeamInvites(String coachEmail, Long teamId) {
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        teamStaffRepository.findByUserId(coach.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));
        return teamInviteRepository.findByTeamId(teamId);
    }

    /**
     * Coach revokes a pending invite.
     */
    @Transactional
    public void revokeInvite(String coachEmail, Long teamId, Long inviteId) {
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        teamStaffRepository.findByUserId(coach.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        TeamInvite invite = teamInviteRepository.findById(inviteId)
                .orElseThrow(() -> new RuntimeException("Invite not found"));
        if (!invite.getTeam().getId().equals(teamId)) {
            throw new RuntimeException("This invite does not belong to your team");
        }
        invite.setStatus("REVOKED");
        teamInviteRepository.save(invite);
    }

    // ─── Helpers ────────────────────────────────────────────────

    private void validateAccountType(User user, String targetAccountType) {
        if (user.getAccountType() == null) return;
        if (targetAccountType.equalsIgnoreCase("PLAYER") && user.getAccountType() != AccountType.PLAYER) {
            throw new IllegalStateException("This invite is for player accounts only.");
        }
        if (targetAccountType.equalsIgnoreCase("COACH") && user.getAccountType() != AccountType.COACH) {
            throw new IllegalStateException("This invite is for coach accounts only.");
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

    void recordRedemption(TeamInvite invite, User user) {
        inviteRedemptionRepository.save(InviteRedemption.builder()
                .invite(invite)
                .redeemedBy(user)
                .status("PENDING")
                .build());
        invite.setUseCount(invite.getUseCount() + 1);
        if (invite.getMaxUses() != null && invite.getUseCount() >= invite.getMaxUses()) {
            invite.setStatus("EXHAUSTED");
        }
        teamInviteRepository.save(invite);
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
