package com.dtached.service;

import com.dtached.dto.CoachTeamDTO;
import com.dtached.exception.UserNotFoundException;
import com.dtached.mapper.TeamMapper;
import com.dtached.model.TeamStaff;
import com.dtached.model.User;
import com.dtached.repository.TeamStaffRepository;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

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
    private final TeamMapper teamMapper;

    /**
     * Returns the list of teams the caller belongs to, formatted for the
     * coach dashboard. Replaces the direct-repo getMyTeams block in
     * CoachController (lines 261-277).
     */
    public List<CoachTeamDTO> getMyTeamsData(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(user.getId());
        return staffEntries.stream()
                .map(s -> teamMapper.toCoachTeamDTO(s.getTeam(), s.getRole().name()))
                .toList();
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
