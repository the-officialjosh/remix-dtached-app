package com.dtached.team.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.coach.infrastructure.repository.CoachDivisionScopeRepository;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.shared.domain.enums.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import com.dtached.team.application.service.TeamService;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

/**
 * Manages the team ↔ division relationship: creating/deleting divisions on a team,
 * listing divisions, and assigning players to divisions.
 *
 * <p>Extracted from {@code MembershipService} (#529) to satisfy the
 * "≤5 repositories per service" exit criterion of #326.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TeamDivisionAssignmentService {

    private final TeamDivisionRepository teamDivisionRepository;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;
    private final CoachDivisionScopeRepository coachDivisionScopeRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;
    private final TeamService teamService;
    private final TeamAuthorizationHelper authHelper;
    private final AuditService auditService;

    // ─── Team Division CRUD ─────────────────────────────────────

    /**
     * Create a new division with auto-generated invite codes.
     */
    @Transactional
    public TeamDivision createDivision(Long teamId, String name, String nameFr) {
        Team team = teamService.findById(teamId);

        TeamDivision div = TeamDivision.builder()
                .team(team)
                .name(name)
                .nameFr(nameFr)
                .status("ACTIVE")
                .build();
        div.generateInviteCodes(team.getTeamTag());

        div = teamDivisionRepository.save(div);
        log.info("[DIVISION] Created: {} for team {} (playerCode={}, coachCode={})",
                name, team.getName(), div.getPlayerInviteCode(), div.getCoachInviteCode());
        return div;
    }

    /**
     * Get all divisions for a team.
     */
    public List<TeamDivision> getTeamDivisions(Long teamId) {
        return teamDivisionRepository.findByTeamIdAndStatus(teamId, "ACTIVE");
    }

    /**
     * Delete a division: removes all player assignments and coach scopes,
     * then deletes the division itself. Only HEAD_COACH can delete.
     */
    @Transactional
    public void deleteDivision(Long teamId, Long divisionId, Long actorUserId) {
        User actor = userService.findById(actorUserId);
        TeamDivision division = authHelper.requireDivisionOnTeam(divisionId, teamId);

        // Only HEAD_COACH can delete divisions
        authHelper.requireManagerRole(actor, teamId,
                Set.of(TeamStaffRole.HEAD_COACH),
                "Only the Head Coach can delete divisions");

        // Remove all player assignments for this division
        playerDivisionAssignmentRepository.deleteByDivisionId(divisionId);
        // Remove all coach scopes for this division
        coachDivisionScopeRepository.deleteByDivisionId(divisionId);
        // Delete the division
        teamDivisionRepository.delete(division);

        auditService.logAction("TEAM_DIVISIONS", divisionId, "DIVISION_DELETED", null, null,
                "Division " + division.getName() + " deleted from team " + teamId + " by user " + actorUserId);
        log.info("[DIVISION] Deleted division {} ({}) from team {}", divisionId, division.getName(), teamId);
    }

    // ─── Player ↔ Division Assignment ───────────────────────────

    /**
     * Get players in a specific division.
     */
    public List<Player> getPlayersInDivision(Long divisionId) {
        var assignments = playerDivisionAssignmentRepository.findByDivisionId(divisionId);
        return assignments.stream()
                .filter(a -> a.getStatus() == DivisionAssignmentStatus.ACTIVE)
                .map(PlayerDivisionAssignment::getPlayer)
                .collect(Collectors.toList());
    }

    /**
     * Reassign a player to a different division.
     * Deactivates current assignments and creates a new ACTIVE one.
     */
    @Transactional
    public void reassignPlayerDivision(Long playerId, Long divisionId, Long actorUserId) {
        User actor = userService.findById(actorUserId);
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));
        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not currently assigned to a team");
        }

        TeamDivision div = authHelper.requireDivisionOnTeam(divisionId, player.getTeam().getId());
        requireDivisionAssignmentAccess(actor, player.getTeam().getId(), div.getId());

        // Deactivate all existing assignments
        var existing = playerDivisionAssignmentRepository.findByPlayerId(playerId);
        existing.forEach(da -> da.setStatus(DivisionAssignmentStatus.REMOVED));
        playerDivisionAssignmentRepository.saveAll(existing);

        // Create new active assignment
        playerDivisionAssignmentRepository.save(PlayerDivisionAssignment.builder()
                .player(player)
                .division(div)
                .status(DivisionAssignmentStatus.ACTIVE)
                .build());

        log.info("[DIVISION] Reassigned player {} to division {}", playerId, div.getName());
    }

    // ─── Helpers ────────────────────────────────────────────────

    private void requireDivisionAssignmentAccess(User actor, Long teamId, Long divisionId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }

        TeamStaff staff = authHelper.requireActiveStaff(actor.getId(), teamId);
        if (staff.getRole() == TeamStaffRole.HEAD_COACH || staff.getRole() == TeamStaffRole.TEAM_MANAGER) {
            return;
        }
        // Non-head-coach, non-team-manager staff need an explicit scope entry
        if (!coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(staff.getId(), divisionId)) {
            throw new AccessDeniedException("You are not authorized to manage this division");
        }
    }
}
