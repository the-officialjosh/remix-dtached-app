package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.AccountType;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages team invite creation, redemption, and lifecycle.
 *
 * <p>Three invite mechanisms:
 * <ol>
 *   <li><b>Division codes</b> (auto-generated) — each division has a player code + coach code</li>
 *   <li><b>Direct invite</b> — coach looks up user by email, invite appears on player's dashboard</li>
 *   <li><b>Static team code</b> — legacy team-level invite code</li>
 * </ol>
 *
 * <p>All invites require pending approval from head coach after acceptance.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InviteService {

    private final TeamInviteRepository teamInviteRepository;
    private final InviteRedemptionRepository inviteRedemptionRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final MembershipService membershipService;

    // ─── Division Code Invite (auto-generated, shareable) ───────

    /**
     * Get public info about any invite code (division code, team_invite, or static team code).
     */
    public Map<String, Object> getInviteInfo(String code) {
        String upperCode = code.toUpperCase().trim();

        // 1. Try division player invite code
        var divByPlayer = teamDivisionRepository.findByPlayerInviteCode(upperCode);
        if (divByPlayer.isPresent()) {
            TeamDivision div = divByPlayer.get();
            Map<String, Object> info = new HashMap<>();
            info.put("teamName", div.getTeam().getName());
            info.put("teamId", div.getTeam().getId());
            info.put("divisionId", div.getId());
            info.put("divisionName", div.getName());
            info.put("targetAccountType", "PLAYER");
            info.put("inviteType", "DIVISION");
            info.put("isActive", "ACTIVE".equals(div.getStatus()));
            info.put("useCount", div.getPlayerCodeUseCount());
            info.put("maxUses", div.getPlayerCodeMaxUses());
            return info;
        }

        // 2. Try division coach invite code
        var divByCoach = teamDivisionRepository.findByCoachInviteCode(upperCode);
        if (divByCoach.isPresent()) {
            TeamDivision div = divByCoach.get();
            Map<String, Object> info = new HashMap<>();
            info.put("teamName", div.getTeam().getName());
            info.put("teamId", div.getTeam().getId());
            info.put("divisionId", div.getId());
            info.put("divisionName", div.getName());
            info.put("targetAccountType", "COACH");
            info.put("inviteType", "DIVISION");
            info.put("isActive", "ACTIVE".equals(div.getStatus()));
            info.put("useCount", div.getCoachCodeUseCount());
            info.put("maxUses", div.getCoachCodeMaxUses());
            return info;
        }

        // 3. Try dynamic team invite (team_invites table)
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
                List<Map<String, Object>> divisions = membershipService.getTeamDivisions(invite.getTeam().getId())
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

    // ─── Redeem Any Code ────────────────────────────────────────

    /**
     * User redeems an invite code (division code, team_invite, or static team code).
     * Routes through MembershipService for proper pending membership.
     */
    @Transactional
    public Map<String, Object> redeemInvite(String userEmail, String code) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        String upperCode = code.toUpperCase().trim();

        // 1. Try division player code
        var divByPlayer = teamDivisionRepository.findByPlayerInviteCode(upperCode);
        if (divByPlayer.isPresent()) {
            TeamDivision div = divByPlayer.get();
            validateAccountType(user, "PLAYER");
            // Atomic max-uses check + increment (prevents race condition)
            if (div.getPlayerCodeMaxUses() != null) {
                int updated = teamDivisionRepository.incrementPlayerCodeUseCount(div.getId());
                if (updated == 0) {
                    throw new IllegalStateException("Invite code has reached maximum uses");
                }
            }
            Player player = membershipService.joinTeamAsPlayer(
                    user.getId(), div.getTeam().getId(), List.of(div.getId()));
            return buildResult(div.getTeam(), "PLAYER", player.getMembershipStatus(),
                    Map.of("playerId", player.getId(), "divisionName", div.getName()));
        }

        // 2. Try division coach code
        var divByCoach = teamDivisionRepository.findByCoachInviteCode(upperCode);
        if (divByCoach.isPresent()) {
            TeamDivision div = divByCoach.get();
            validateAccountType(user, "COACH");
            // Atomic max-uses check + increment (prevents race condition)
            if (div.getCoachCodeMaxUses() != null) {
                int updated = teamDivisionRepository.incrementCoachCodeUseCount(div.getId());
                if (updated == 0) {
                    throw new IllegalStateException("Invite code has reached maximum uses");
                }
            }
            TeamStaff staff = membershipService.joinTeamAsCoach(
                    user.getId(), div.getTeam().getId(), TeamStaffRole.ASSISTANT_COACH, List.of(div.getId()));
            return buildResult(div.getTeam(), "COACH", staff.getStatus(),
                    Map.of("teamStaffId", staff.getId(), "divisionName", div.getName()));
        }

        // 3. Try dynamic team invite
        TeamInvite invite = teamInviteRepository.findByInviteCode(upperCode).orElse(null);
        if (invite != null) {
            validateTeamInvite(invite, user);
            String targetAccountType = invite.getTargetAccountType() != null ? invite.getTargetAccountType() : "PLAYER";
            validateAccountType(user, targetAccountType);
            List<Long> divisionIds = parseDivisionIds(invite);

            Map<String, Object> result;
            if (targetAccountType.equalsIgnoreCase("COACH")) {
                String targetRole = invite.getTargetRole() != null ? invite.getTargetRole() : "ASSISTANT_COACH";
                TeamStaff staff = membershipService.joinTeamAsCoach(
                        user.getId(), invite.getTeam().getId(), TeamStaffRole.valueOf(targetRole), divisionIds);
                result = buildResult(invite.getTeam(), "COACH", staff.getStatus(),
                        Map.of("teamStaffId", staff.getId()));
            } else {
                Player player = membershipService.joinTeamAsPlayer(
                        user.getId(), invite.getTeam().getId(), divisionIds);
                result = buildResult(invite.getTeam(), "PLAYER", player.getMembershipStatus(),
                        Map.of("playerId", player.getId()));
            }

            recordRedemption(invite, user);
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

    // ─── Direct Invite (coach sends to user by email) ───────────

    /**
     * Coach sends a direct invite to a user by email.
     * The invite appears on the player/coach's dashboard — no email sent.
     *
     * @return the invite, or throws if user not found on platform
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

        // If email provided, validate target user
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
     * Player accepts a direct invite from their dashboard.
     * This then routes through MembershipService to create pending membership.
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
            TeamStaff staff = membershipService.joinTeamAsCoach(
                    user.getId(), invite.getTeam().getId(), TeamStaffRole.valueOf(role), divisionIds);
            result = buildResult(invite.getTeam(), "COACH", staff.getStatus(),
                    Map.of("teamStaffId", staff.getId()));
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
     * Get pending direct invites for a user (shows on their dashboard).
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

    // ─── Coach Management ───────────────────────────────────────

    /**
     * Backward-compatible sendInvite (delegates to createInvite with PLAYER defaults).
     */
    @Transactional
    public TeamInvite sendInvite(String coachEmail, Long teamId, String playerEmail) {
        return sendDirectInvite(coachEmail, teamId, null, playerEmail, "PLAYER");
    }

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
        if (user.getAccountType() == null) return; // Not set yet — allow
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

    private void recordRedemption(TeamInvite invite, User user) {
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
