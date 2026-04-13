package com.dtached.dtached.service;

import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.TeamStaff;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.TeamStaffRole;
import com.dtached.dtached.repository.TeamStaffRepository;
import com.dtached.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Shared utility for team authorization checks.
 * Extracts the repeated "find staff entry + verify role" pattern
 * duplicated across 9+ services (23+ call sites).
 */
@Component
@RequiredArgsConstructor
public class TeamAuthorizationHelper {

    private final TeamStaffRepository teamStaffRepository;
    private final UserRepository userRepository;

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
     * Resolve user by email, throw if not found.
     */
    public User requireUser(String email) {
        return userRepository.findByEmail(email.toLowerCase().trim())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
}
