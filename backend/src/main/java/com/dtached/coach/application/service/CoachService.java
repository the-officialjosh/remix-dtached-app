package com.dtached.coach.application.service;

import com.dtached.team.api.response.CoachTeamDTO;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import com.dtached.team.application.service.TeamOnboardingService;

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
