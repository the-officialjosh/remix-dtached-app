package com.dtached.team.application.service;

import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.api.response.PendingMembershipDTO;
import com.dtached.coach.domain.entity.CoachDivisionScope;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.coach.infrastructure.repository.CoachDivisionScopeRepository;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.team.domain.event.CoachInvited;
import com.dtached.shared.domain.enums.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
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
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.player.domain.entity.Player;

/**
 * Manages coach-side team staff assignment and each coach's division scope
 * (which divisions a given coach can manage).
 *
 * <p>Extracted from {@code MembershipService} (#529) to satisfy the
 * "≤5 repositories per service" exit criterion of #326.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CoachMembershipService {

    private final TeamStaffRepository teamStaffRepository;
    private final CoachDivisionScopeRepository coachDivisionScopeRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final UserService userService;
    private final TeamService teamService;
    private final TeamMapper teamMapper;
    private final TeamAuthorizationHelper authHelper;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    // ─── Coach Membership ───────────────────────────────────────

    /**
     * Get all teams a coach belongs to.
     */
    public List<Map<String, Object>> getCoachTeams(String email) {
        User user = userService.findByEmail(email);
        List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(user.getId());
        return staffEntries.stream()
                .filter(s -> "ACTIVE".equals(s.getStatus()))
                .map(s -> {
                    var scopes = coachDivisionScopeRepository.findByTeamStaffId(s.getId());
                    return Map.<String, Object>of(
                            "teamStaffId", s.getId(),
                            "teamId", s.getTeam().getId(),
                            "teamName", s.getTeam().getName(),
                            "role", s.getRole().name(),
                            "status", s.getStatus(),
                            "managedDivisions", scopes.stream()
                                    .map(sc -> Map.of("id", sc.getDivision().getId(), "name", sc.getDivision().getName()))
                                    .collect(Collectors.toList())
                    );
                }).collect(Collectors.toList());
    }

    /**
     * Create a pending coach membership for a team.
     */
    @Transactional
    public TeamStaff joinTeamAsCoach(Long userId, Long teamId, TeamStaffRole role, List<Long> divisionIds) {
        User user = userService.findById(userId);
        Team team = teamService.findById(teamId);

        if (user.getAccountType() == AccountType.PLAYER) {
            throw new IllegalStateException("Player accounts cannot join teams as coaches.");
        }

        // Check if already staff on this team
        var existing = teamStaffRepository.findByUserIdAndTeamId(userId, teamId);
        if (existing.isPresent()) {
            throw new IllegalStateException("Already staff on this team");
        }

        TeamStaff staff = teamStaffRepository.save(TeamStaff.builder()
                .user(user)
                .team(team)
                .role(role)
                .status("PENDING_APPROVAL")
                .build());

        // Set division scope
        for (Long divId : divisionIds) {
            TeamDivision div = teamDivisionRepository.findById(divId)
                    .orElseThrow(() -> new RuntimeException("Division not found: " + divId));
            coachDivisionScopeRepository.save(CoachDivisionScope.builder()
                    .teamStaff(staff)
                    .division(div)
                    .build());
        }

        // RFC B1: audit + head-coach notification handled by listeners.
        events.publishEvent(CoachInvited.of(
                staff.getId(), user.getId(), user.getEmail(),
                team.getId(), team.getName(),
                role == null ? null : role.name(),
                divisionIds,
                null /* invitedByUserId — join-request flow has no inviter */));
        return staff;
    }

    @Transactional(readOnly = true)
    public List<PendingMembershipDTO> pendingMemberships(User actor, Long teamId) {
        requireMembershipManager(actor, teamId);
        Team team = teamService.findById(teamId);
        return java.util.stream.Stream.concat(
                team.getPlayers().stream()
                        .filter(p -> "PENDING_APPROVAL".equals(p.getMembershipStatus()))
                        .map(teamMapper::pendingPlayer),
                team.getStaff().stream()
                        .filter(s -> "PENDING_APPROVAL".equals(s.getStatus()))
                        .map(teamMapper::pendingCoach)
        ).toList();
    }

    @Transactional
    public void rejectCoachMembership(Long teamStaffId, User actor) {
        TeamStaff staff = pendingStaff(teamStaffId, actor);
        // Release the unique user/team pair so a rejected coach can apply again.
        coachDivisionScopeRepository.deleteByTeamStaffId(teamStaffId);
        teamStaffRepository.delete(staff);
        auditService.logAction("TEAM_STAFF", teamStaffId, "MEMBERSHIP_REJECTED", null, null,
                "Coach membership rejected by user " + actor.getId());
    }

    private TeamStaff pendingStaff(Long teamStaffId, User actor) {
        TeamStaff staff = teamStaffRepository.findById(teamStaffId)
                .orElseThrow(() -> new RuntimeException("Staff record not found"));
        requireMembershipManager(actor, staff.getTeam().getId());
        if (!"PENDING_APPROVAL".equals(staff.getStatus())) {
            throw new IllegalStateException("Staff is not pending approval");
        }
        return staff;
    }

    /**
     * Head coach approves a pending coach membership.
     */
    @Transactional
    public void approveCoachMembership(Long teamStaffId, Long approverUserId) {
        User approver = userService.findById(approverUserId);
        TeamStaff staff = pendingStaff(teamStaffId, approver);

        staff.setStatus("ACTIVE");
        staff.setApprovedByUserId(approverUserId);
        teamStaffRepository.save(staff);

        auditService.logAction("TEAM_STAFF", teamStaffId, "MEMBERSHIP_APPROVED", null, null,
                "Coach membership approved by user " + approverUserId);
    }

    // ─── Coach Division Scope ───────────────────────────────────

    /**
     * Get divisions a coach can manage (based on their scope).
     */
    public List<TeamDivision> getManagedDivisions(Long actorUserId, Long teamStaffId) {
        User actor = userService.findById(actorUserId);
        TeamStaff staff = teamStaffRepository.findById(teamStaffId)
                .orElseThrow(() -> new RuntimeException("Staff not found"));
        requireTeamViewer(actor, staff.getTeam().getId());

        return coachDivisionScopeRepository.findByTeamStaffId(teamStaffId)
                .stream()
                .map(CoachDivisionScope::getDivision)
                .collect(Collectors.toList());
    }

    /**
     * Get coaches assigned to manage a specific division.
     */
    public List<Map<String, Object>> getCoachesForDivision(Long divisionId) {
        return coachDivisionScopeRepository.findByDivisionId(divisionId)
                .stream()
                .map(scope -> {
                    TeamStaff staff = scope.getTeamStaff();
                    User user = staff.getUser();
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("staffId", staff.getId());
                    m.put("name", user != null ? user.getFirstName() + " " + user.getLastName() : "Unknown");
                    m.put("role", staff.getRole() != null ? staff.getRole().name() : "COACH");
                    return m;
                })
                .collect(Collectors.toList());
    }

    /**
     * Replace the set of divisions a coach manages.
     */
    @Transactional
    public List<TeamDivision> updateManagedDivisions(Long actorUserId, Long teamStaffId, List<Long> divisionIds) {
        User actor = userService.findById(actorUserId);
        TeamStaff staff = teamStaffRepository.findById(teamStaffId)
                .orElseThrow(() -> new RuntimeException("Staff not found"));
        requireDivisionScopeManager(actor, staff.getTeam().getId());

        coachDivisionScopeRepository.deleteByTeamStaffId(teamStaffId);
        coachDivisionScopeRepository.flush();

        for (Long divId : divisionIds) {
            TeamDivision div = authHelper.requireDivisionOnTeam(divId, staff.getTeam().getId());
            coachDivisionScopeRepository.save(CoachDivisionScope.builder()
                    .teamStaff(staff)
                    .division(div)
                    .build());
        }

        log.info("[DIVISION_SCOPE] Updated managed divisions for teamStaff {} -> {}", teamStaffId, divisionIds);
        return getManagedDivisions(actorUserId, teamStaffId);
    }

    /**
     * Regenerate invite codes for a division. Only HEAD_COACH can do this.
     */
    @Transactional
    public void regenerateDivisionInviteCodes(Long divisionId, String coachEmail) {
        User user = userService.findByEmail(coachEmail);
        TeamDivision div = teamDivisionRepository.findById(divisionId)
                .orElseThrow(() -> new RuntimeException("Division not found"));
        TeamStaff staff = teamStaffRepository.findByUserId(user.getId())
                .stream()
                .filter(s -> s.getTeam().getId().equals(div.getTeam().getId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));
        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new IllegalStateException("Only the Head Coach can regenerate invite codes");
        }
        div.generateInviteCodes(div.getTeam().getTeamTag());
        div.setPlayerCodeUseCount(0);
        div.setCoachCodeUseCount(0);
        teamDivisionRepository.save(div);
        log.info("[DIVISION] Regenerated invite codes for {} (team {})", div.getName(), div.getTeam().getName());
    }

    /**
     * Check if a coach has access to a specific division.
     */
    public boolean coachHasDivisionAccess(Long teamStaffId, Long divisionId) {
        // Head coaches always have access
        TeamStaff staff = teamStaffRepository.findById(teamStaffId).orElse(null);
        if (staff != null && staff.getRole() == TeamStaffRole.HEAD_COACH) {
            return true;
        }
        return coachDivisionScopeRepository.existsByTeamStaffIdAndDivisionId(teamStaffId, divisionId);
    }

    /**
     * Looks up the TeamStaff record for a user on a given team.
     * Used by MembershipController#getManagedDivisions and
     * #updateManagedDivisions to avoid direct teamStaffRepository calls (#270).
     */
    public TeamStaff getTeamStaffByUserIdAndTeamId(Long userId, Long teamId) {
        return teamStaffRepository.findByUserIdAndTeamId(userId, teamId)
                .orElseThrow(() -> new RuntimeException("Not staff on this team"));
    }

    // ─── Helpers ────────────────────────────────────────────────

    private void requireTeamViewer(User actor, Long teamId) {
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }
        authHelper.requireActiveStaff(actor.getId(), teamId);
    }

    private void requireMembershipManager(User actor, Long teamId) {
        authHelper.requireManagerRole(actor, teamId,
                Set.of(TeamStaffRole.HEAD_COACH, TeamStaffRole.TEAM_MANAGER),
                "Only head coaches or team managers can approve team memberships");
    }

    private void requireDivisionScopeManager(User actor, Long teamId) {
        authHelper.requireManagerRole(actor, teamId,
                Set.of(TeamStaffRole.HEAD_COACH, TeamStaffRole.TEAM_MANAGER),
                "Only head coaches or team managers can update division assignments");
    }
}
