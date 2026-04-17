package com.dtached.service;

import com.dtached.exception.UserNotFoundException;
import com.dtached.model.TeamStaff;
import com.dtached.model.User;
import com.dtached.repository.TeamStaffRepository;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Service-layer delegation for CoachController operations that previously
 * accessed repositories directly (Wave 3 controller-hygiene, #270).
 *
 * <p>Owns:
 * <ul>
 *   <li>{@code getMyTeamsData} — multi-team list for coach/team-manager dashboard</li>
 *   <li>{@code getUserByEmail} — resolves an authenticated principal to a {@link User}</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CoachService {

    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;

    /**
     * Returns the list of teams the caller belongs to, formatted for the
     * coach dashboard. Replaces the direct-repo getMyTeams block in
     * CoachController (lines 261-277).
     */
    public List<Map<String, Object>> getMyTeamsData(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(user.getId());
        List<Map<String, Object>> teams = new ArrayList<>();
        for (TeamStaff s : staffEntries) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getTeam().getId());
            m.put("teamId", s.getTeam().getId());
            m.put("name", s.getTeam().getName());
            m.put("teamName", s.getTeam().getName());
            m.put("teamTag", s.getTeam().getTeamTag());
            m.put("city", s.getTeam().getCity());
            m.put("logoUrl", s.getTeam().getLogoUrl());
            m.put("role", s.getRole().name());
            teams.add(m);
        }
        return teams;
    }

    /**
     * Resolves an authenticated principal email to its {@link User} entity.
     * Used by CoachController endpoints that delegate authorization-style
     * lookups to TeamOnboardingService (changeStaffRole, removeStaff,
     * transferHeadCoach).
     */
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
    }
}
