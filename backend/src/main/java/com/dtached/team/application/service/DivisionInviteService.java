package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.shared.domain.enums.AccountType;
import com.dtached.shared.domain.enums.TeamStaffRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.PlayerMembershipService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.player.domain.entity.Player;

/**
 * Handles division-code invite generation, validation, and redemption.
 *
 * <p>Each division has an auto-generated player invite code and coach invite code.
 * Codes are shareable links; redemption creates a pending membership via
 * {@link PlayerMembershipService} / {@link CoachMembershipService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DivisionInviteService {

    private final TeamDivisionRepository teamDivisionRepository;
    private final UserService userService;
    private final PlayerMembershipService playerMembershipService;
    private final CoachMembershipService coachMembershipService;

    /**
     * Returns invite info for a division player or coach code, or empty if the code
     * does not belong to any division.
     */
    public Optional<Map<String, Object>> getInviteInfo(String upperCode) {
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
            return Optional.of(info);
        }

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
            return Optional.of(info);
        }

        return Optional.empty();
    }

    /**
     * Redeems a division invite code (player or coach). Returns a populated result
     * map, or empty if the code does not match any division code.
     */
    @Transactional
    public Optional<Map<String, Object>> redeemInvite(String userEmail, String upperCode) {
        User user = userService.findByEmail(userEmail);

        var divByPlayer = teamDivisionRepository.findByPlayerInviteCode(upperCode);
        if (divByPlayer.isPresent()) {
            TeamDivision div = divByPlayer.get();
            validateAccountType(user, "PLAYER");
            // Cheap, lock-free pre-check: reject an already-maxed code before doing
            // any join work. Not authoritative under races — the atomic increment
            // below is the real guard.
            if (isCapReached(div.getPlayerCodeMaxUses(), div.getPlayerCodeUseCount())) {
                throw new IllegalStateException("Invite code has reached maximum uses");
            }
            Player player = playerMembershipService.joinTeamAsPlayer(
                    user.getId(), div.getTeam().getId(), List.of(div.getId()));
            // Authoritative cap enforcement AFTER the join: the atomic conditional
            // UPDATE's row lock is held only until this (imminent) commit instead of
            // across the whole join, so concurrent redemptions of the same code no
            // longer serialise behind each other. A 0 result means the code maxed out
            // since the pre-check — the throw rolls the join back.
            if (div.getPlayerCodeMaxUses() != null
                    && teamDivisionRepository.incrementPlayerCodeUseCount(div.getId()) == 0) {
                throw new IllegalStateException("Invite code has reached maximum uses");
            }
            log.info("[INVITE] Division player code redeemed: code={}, team={}, user={}",
                    upperCode, div.getTeam().getName(), userEmail);
            return Optional.of(buildResult(div.getTeam(), "PLAYER", player.getMembershipStatus(),
                    Map.of("playerId", player.getId(), "divisionName", div.getName())));
        }

        var divByCoach = teamDivisionRepository.findByCoachInviteCode(upperCode);
        if (divByCoach.isPresent()) {
            TeamDivision div = divByCoach.get();
            validateAccountType(user, "COACH");
            if (isCapReached(div.getCoachCodeMaxUses(), div.getCoachCodeUseCount())) {
                throw new IllegalStateException("Invite code has reached maximum uses");
            }
            TeamStaff staff = coachMembershipService.joinTeamAsCoach(
                    user.getId(), div.getTeam().getId(), TeamStaffRole.ASSISTANT_COACH, List.of(div.getId()));
            if (div.getCoachCodeMaxUses() != null
                    && teamDivisionRepository.incrementCoachCodeUseCount(div.getId()) == 0) {
                throw new IllegalStateException("Invite code has reached maximum uses");
            }
            log.info("[INVITE] Division coach code redeemed: code={}, team={}, user={}",
                    upperCode, div.getTeam().getName(), userEmail);
            return Optional.of(buildResult(div.getTeam(), "COACH", staff.getStatus(),
                    Map.of("teamStaffId", staff.getId(), "divisionName", div.getName())));
        }

        return Optional.empty();
    }

    // ─── Helpers ────────────────────────────────────────────────

    /**
     * Lock-free, non-authoritative pre-check: true when a capped code is already at
     * or past its max. False for uncapped codes (null max) or an uninitialised count.
     */
    private boolean isCapReached(Integer maxUses, Integer useCount) {
        return maxUses != null && useCount != null && useCount >= maxUses;
    }

    private void validateAccountType(User user, String targetAccountType) {
        if (user.getAccountType() == null) return;
        if (targetAccountType.equalsIgnoreCase("PLAYER") && user.getAccountType() != AccountType.PLAYER) {
            throw new IllegalStateException("This invite is for player accounts only.");
        }
        if (targetAccountType.equalsIgnoreCase("COACH") && user.getAccountType() != AccountType.COACH) {
            throw new IllegalStateException("This invite is for coach accounts only.");
        }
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
