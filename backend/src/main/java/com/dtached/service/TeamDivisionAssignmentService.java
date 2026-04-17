package com.dtached.service;

import com.dtached.model.*;
import com.dtached.model.enums.*;
import com.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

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
    private final TeamStaffRepository teamStaffRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;
    private final TeamService teamService;
    private final AuditService auditService;

    // ─── Team Division CRUD ─────────────────────────────────────

    /**
     * Create a new division with auto-generated invite codes.
     */
    @Transactional
    public TeamDivision createDivision(Long teamId, String name, String nameFr) {
        Team team = teamService.findTeamById(teamId);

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
        TeamDivision division = requireDivisionOnTeam(divisionId, teamId);

        // Only HEAD_COACH can delete divisions
        TeamStaff staff = teamStaffRepository.findByUserIdAndTeamId(actor.getId(), teamId)
                .filter(s -> "ACTIVE".equals(s.getStatus()))
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new AccessDeniedException("Only the Head Coach can delete divisions");
        }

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

        TeamDivision div = requireDivisionOnTeam(divisionId, player.getTeam().getId());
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

    private TeamDivision requireDivisionOnTeam(Long divisionId, Long teamId) {
        TeamDivision division = teamDivisionRepository.findById(divisionId)
                .orElseThrow(() -> new RuntimeException("Division not found: " + divisionId));
        if (!division.getTeam().getId().equals(teamId)) {
            throw new IllegalArgumentException("Division does not belong to this team");
        }
        return division;
    }

    private void requireDivisionAssignmentAccess(User actor, Long teamId, Long divisionId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }

        TeamStaff staff = teamStaffRepository.findByUserIdAndTeamId(actor.getId(), teamId)
                .filter(s -> "ACTIVE".equals(s.getStatus()))
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
        if (staff.getRole() == TeamStaffRole.HEAD_COACH || staff.getRole() == TeamStaffRole.TEAM_MANAGER) {
            return;
        }
        // Non-head-coach, non-team-manager staff need an explicit scope entry
        if (!coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(staff.getId(), divisionId)) {
            throw new AccessDeniedException("You are not authorized to manage this division");
        }
    }
}
