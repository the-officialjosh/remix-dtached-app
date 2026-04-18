package com.dtached.team.application.service;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.infrastructure.repository.TeamDivisionRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import com.dtached.auth.application.service.UserService;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.PlayerMembershipService;

/**
 * Shared utility for team authorization checks.
 * Extracts the repeated "find staff entry + verify role" pattern
 * duplicated across 9+ services (23+ call sites).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TeamAuthorizationHelper {

    private final TeamStaffRepository teamStaffRepository;
    private final TeamDivisionRepository teamDivisionRepository;
    private final UserService userService;

    /**
     * Get the TeamStaff entry for a user on a specific team.
     * Throws if user is not a staff member of the team.
     */
    public TeamStaff requireStaffMember(Long userId, Long teamId) {
        return teamStaffRepository.findByUserIdAndTeamId(userId, teamId)
                .orElseThrow(() -> new AccessDeniedException("You are not a staff member of this team"));
    }

    /**
     * Get the TeamStaff entry for a user on a specific team, by email.
     */
    public TeamStaff requireStaffMember(String email, Long teamId) {
        User user = requireUser(email);
        return requireStaffMember(user.getId(), teamId);
    }

    /**
     * Verify user is HEAD_COACH on the given team. Returns the staff entry.
     */
    public TeamStaff requireHeadCoach(Long userId, Long teamId) {
        TeamStaff staff = requireStaffMember(userId, teamId);
        if (staff.getRole() != TeamStaffRole.HEAD_COACH) {
            throw new AccessDeniedException("Only the Head Coach can perform this action");
        }
        return staff;
    }

    /**
     * Verify user is HEAD_COACH on the given team, by email.
     */
    public TeamStaff requireHeadCoach(String email, Long teamId) {
        User user = requireUser(email);
        return requireHeadCoach(user.getId(), teamId);
    }

    /**
     * Get the first team a user is on (any role). For coaches with one team.
     * Throws if user has no team staff entries.
     */
    public TeamStaff requireAnyTeamStaff(Long userId) {
        return teamStaffRepository.findByUserId(userId).stream().findFirst()
                .orElseThrow(() -> new AccessDeniedException("You are not on any team"));
    }

    /**
     * Get the managed team for a coach by email + teamId.
     * Returns the Team entity after verifying access.
     */
    public Team requireManagedTeam(String email, Long teamId) {
        TeamStaff staff = requireStaffMember(email, teamId);
        return staff.getTeam();
    }

    /**
     * Get all staff entries for a user (for multi-team coaches).
     */
    public List<TeamStaff> getStaffEntries(Long userId) {
        return teamStaffRepository.findByUserId(userId);
    }

    /**
     * Require the user is an ACTIVE staff member on the given team.
     * Throws {@link AccessDeniedException} if they are not staff or their
     * status is anything other than ACTIVE (e.g. PENDING_APPROVAL).
     *
     * <p>Use this when a guard must distinguish "not staff" from
     * "pending approval" — callers that only need to verify staff membership
     * regardless of status should use {@link #requireStaffMember(Long, Long)}.
     *
     * @param userId the authenticated user
     * @param teamId the team to check membership for
     * @return the ACTIVE {@link TeamStaff} record
     */
    @Transactional(readOnly = true)
    public TeamStaff requireActiveStaff(Long userId, Long teamId) {
        return teamStaffRepository.findByUserIdAndTeamId(userId, teamId)
                .filter(s -> "ACTIVE".equals(s.getStatus()))
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
    }

    /**
     * Require the user is an ACTIVE staff member on the given team AND
     * holds one of the roles in {@code allowed}. ADMIN users bypass this check.
     *
     * <p>Covers the "only HEAD_COACH or TEAM_MANAGER can do X" pattern shared
     * by {@code PlayerMembershipService}, {@code CoachMembershipService}, and
     * others.
     *
     * @param actor   the resolved {@link User} (already loaded by the caller)
     * @param teamId  the team to check
     * @param allowed permitted roles (e.g. {@code Set.of(HEAD_COACH, TEAM_MANAGER)})
     * @param action  short human-readable description for the error message
     * @return the ACTIVE {@link TeamStaff} record
     */
    @Transactional(readOnly = true)
    public TeamStaff requireManagerRole(User actor, Long teamId,
                                        Set<TeamStaffRole> allowed, String action) {
        if (actor.getRole() == UserRole.ADMIN) {
            log.debug("[AUTH] Admin {} bypasses requireManagerRole for team {}", actor.getId(), teamId);
            return null;
        }
        TeamStaff staff = requireActiveStaff(actor.getId(), teamId);
        if (!allowed.contains(staff.getRole())) {
            throw new AccessDeniedException(action);
        }
        return staff;
    }

    /**
     * Require the given division belongs to the given team.
     * Throws {@link RuntimeException} if the division is not found, or
     * {@link IllegalArgumentException} if it belongs to a different team.
     *
     * @param divisionId the division to look up
     * @param teamId     the expected owning team
     * @return the {@link TeamDivision} entity
     */
    @Transactional(readOnly = true)
    public TeamDivision requireDivisionOnTeam(Long divisionId, Long teamId) {
        TeamDivision division = teamDivisionRepository.findById(divisionId)
                .orElseThrow(() -> new RuntimeException("Division not found: " + divisionId));
        if (!division.getTeam().getId().equals(teamId)) {
            throw new IllegalArgumentException("Division does not belong to this team");
        }
        return division;
    }

    /**
     * Resolve user by email, throw if not found.
     */
    public User requireUser(String email) {
        return userService.findByEmail(email.toLowerCase().trim());
    }
}
