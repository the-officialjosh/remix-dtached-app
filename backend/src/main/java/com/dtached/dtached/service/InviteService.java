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
 * <p>Invite flow:
 * <ol>
 *   <li>Coach creates invite with {@code targetAccountType}, optional {@code targetRole}, and {@code divisionIds}</li>
 *   <li>Invite code is generated and shared</li>
 *   <li>Player/coach redeems invite → routed through {@link MembershipService} for pending approval</li>
 *   <li>Head coach approves → membership + division assignments activated</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InviteService {

    private final TeamInviteRepository teamInviteRepository;
    private final InviteRedemptionRepository inviteRedemptionRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final MembershipService membershipService;

    // ─── Create Invite ──────────────────────────────────────────

    /**
     * Coach creates an invite for their team.
     *
     * @param coachEmail coach creating the invite
     * @param teamId     team to invite to
     * @param email      optional — lock invite to a specific email
     * @param targetAccountType PLAYER or COACH
     * @param targetRole for coach invites: ASSISTANT_COACH, TEAM_MANAGER, etc.
     * @param divisionIds divisions the invitee will be assigned to
     */
    @Transactional
    public TeamInvite createInvite(String coachEmail, Long teamId, String email,
                                   String targetAccountType, String targetRole,
                                   List<Long> divisionIds) {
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

        String code = "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // Convert division IDs to comma-separated string for storage
        String allowedDivisionIds = (divisionIds != null && !divisionIds.isEmpty())
                ? divisionIds.stream().map(String::valueOf).collect(Collectors.joining(","))
                : null;

        TeamInvite invite = teamInviteRepository.save(TeamInvite.builder()
                .team(team)
                .inviteCode(code)
                .email(email != null ? email.trim().toLowerCase() : null)
                .status("ACTIVE")
                .targetAccountType(targetAccountType != null ? targetAccountType.toUpperCase() : "PLAYER")
                .targetRole(targetRole)
                .allowedDivisionIds(allowedDivisionIds)
                .maxUses(targetAccountType != null && targetAccountType.equalsIgnoreCase("COACH") ? 1 : 50)
                .createdBy(coach)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build());

        log.info("[INVITE] Created: code={}, team={}, type={}, role={}, divisions={}",
                code, team.getName(), targetAccountType, targetRole, allowedDivisionIds);

        return invite;
    }

    /**
     * Backward-compatible sendInvite (delegates to createInvite with PLAYER defaults).
     */
    @Transactional
    public TeamInvite sendInvite(String coachEmail, Long teamId, String playerEmail) {
        return createInvite(coachEmail, teamId, playerEmail, "PLAYER", null, List.of());
    }

    // ─── Redeem Invite ──────────────────────────────────────────

    /**
     * User redeems an invite code. Routes through MembershipService
     * to create proper pending membership with player card + division assignments.
     *
     * @return result message
     */
    @Transactional
    public Map<String, Object> redeemInvite(String userEmail, String code) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 1. Look up invite — try team_invites table first, then static team invite code
        TeamInvite invite = teamInviteRepository.findByInviteCode(code).orElse(null);
        Team targetTeam;

        if (invite != null) {
            // Dynamic invite from team_invites table
            validateInvite(invite, user);
            targetTeam = invite.getTeam();
        } else {
            // Static team invite code (on teams table)
            targetTeam = teamRepository.findByInviteCode(code.toUpperCase().trim())
                    .orElseThrow(() -> new RuntimeException("Invalid invite code"));
            // For static codes, treat as PLAYER invite with no division scoping
        }

        // 2. Check account type compatibility
        String targetAccountType = invite != null && invite.getTargetAccountType() != null
                ? invite.getTargetAccountType() : "PLAYER";

        if (user.getAccountType() != null) {
            if (targetAccountType.equalsIgnoreCase("PLAYER") && user.getAccountType() != AccountType.PLAYER) {
                throw new IllegalStateException("This invite is for player accounts only.");
            }
            if (targetAccountType.equalsIgnoreCase("COACH") && user.getAccountType() != AccountType.COACH) {
                throw new IllegalStateException("This invite is for coach accounts only.");
            }
        }

        // 3. Parse division IDs from invite
        List<Long> divisionIds = parseDivisionIds(invite);

        // 4. Route through MembershipService
        Map<String, Object> result = new HashMap<>();
        result.put("teamName", targetTeam.getName());
        result.put("teamId", targetTeam.getId());

        if (targetAccountType.equalsIgnoreCase("COACH")) {
            String targetRole = invite != null && invite.getTargetRole() != null
                    ? invite.getTargetRole() : "ASSISTANT_COACH";
            TeamStaffRole role = TeamStaffRole.valueOf(targetRole);
            TeamStaff staff = membershipService.joinTeamAsCoach(user.getId(), targetTeam.getId(), role, divisionIds);
            result.put("status", staff.getStatus());
            result.put("type", "COACH");
            result.put("teamStaffId", staff.getId());
        } else {
            Player player = membershipService.joinTeamAsPlayer(user.getId(), targetTeam.getId(), divisionIds);
            result.put("status", player.getMembershipStatus());
            result.put("type", "PLAYER");
            result.put("playerId", player.getId());
        }

        // 5. Record redemption + increment use count
        if (invite != null) {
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

        log.info("[INVITE] Redeemed: code={}, user={}, team={}, type={}",
                code, userEmail, targetTeam.getName(), targetAccountType);

        result.put("message", "Request submitted for " + targetTeam.getName() + ". Awaiting coach approval.");
        return result;
    }

    /**
     * Backward-compatible acceptInvite (delegates to redeemInvite, returns message string).
     */
    @Transactional
    public String acceptInvite(String playerEmail, String code) {
        Map<String, Object> result = redeemInvite(playerEmail, code);
        return (String) result.get("message");
    }

    // ─── Invite Info (public preview) ───────────────────────────

    /**
     * Get public info about an invite code (team name, divisions, type).
     * No auth required — used by the invite redemption page.
     */
    public Map<String, Object> getInviteInfo(String code) {
        // Try dynamic invite first
        TeamInvite invite = teamInviteRepository.findByInviteCode(code).orElse(null);
        if (invite != null) {
            Map<String, Object> info = new HashMap<>();
            info.put("teamName", invite.getTeam().getName());
            info.put("teamId", invite.getTeam().getId());
            info.put("targetAccountType", invite.getTargetAccountType() != null ? invite.getTargetAccountType() : "PLAYER");
            info.put("targetRole", invite.getTargetRole());
            info.put("isActive", "ACTIVE".equals(invite.getStatus()) || "PENDING".equals(invite.getStatus()));
            info.put("inviteType", "DYNAMIC");

            // Resolve division names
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

        // Try static team invite code
        Team team = teamRepository.findByInviteCode(code.toUpperCase().trim()).orElse(null);
        if (team != null) {
            return Map.of(
                    "teamName", team.getName(),
                    "teamId", team.getId(),
                    "targetAccountType", "PLAYER",
                    "isActive", true,
                    "inviteType", "STATIC",
                    "divisions", List.of()
            );
        }

        throw new RuntimeException("Invalid invite code");
    }

    // ─── Coach Management ───────────────────────────────────────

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

    private void validateInvite(TeamInvite invite, User user) {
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
}
