package com.dtached.dtached.service;

import com.dtached.dtached.dto.PlayerDTO;
import com.dtached.dtached.dto.TeamDTO;
import com.dtached.dtached.mapper.TeamMapper;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.TeamStaff;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.DivisionAssignmentStatus;
import com.dtached.dtached.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final TeamMapper teamMapper;
    private final PaymentService paymentService;
    private final StorageService storageService;
    private final PlayerDivisionAssignmentRepository playerDivisionAssignmentRepository;

    @Cacheable(value = "teams", key = "#type")
    public List<TeamDTO> getTeamsByType(String type) {
        List<TeamDTO> teams = teamMapper.toDTOList(teamRepository.findByType(type));
        // Strip roster from public endpoint — roster is private to team members
        teams.forEach(t -> t.setRoster(null));
        return teams;
    }

    // Teams are now provisioned by admin via TeamOnboardingService.provisionTeam()

    public TeamDTO getMyTeam(String email) {
        TeamDTO dto = teamMapper.toDTO(getManagedTeam(email));
        enrichRosterDivisions(dto);
        return dto;
    }

    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public TeamDTO updateMyTeam(String email, java.util.Map<String, Object> body) {
        Team team = getManagedTeam(email);

        if (body.containsKey("name") && body.get("name") instanceof String name && !name.isBlank()) {
            team.setName(name.trim());
        }
        if (body.containsKey("bio")) {
            team.setBio(body.get("bio") instanceof String bio && !bio.isBlank() ? bio.trim() : null);
        }
        if (body.containsKey("city")) {
            team.setCity(body.get("city") instanceof String city && !city.isBlank() ? city.trim() : null);
        }
        if (body.containsKey("provinceState")) {
            team.setProvinceState(body.get("provinceState") instanceof String province && !province.isBlank() ? province.trim() : null);
        }
        if (body.containsKey("logoUrl")) {
            // Delete old logo from bucket if it was a bucket file
            String oldLogo = team.getLogoUrl();
            if (oldLogo != null && oldLogo.contains("/api/files/")) {
                String key = oldLogo.substring(oldLogo.indexOf("/api/files/") + "/api/files/".length());
                storageService.deleteFile(key);
            }
            team.setLogoUrl(body.get("logoUrl") instanceof String logo && !logo.isBlank() ? logo : null);
        }

        return teamMapper.toDTO(teamRepository.save(team));
    }

    public java.util.Map<String, Object> getMyTeamPaymentSummary(String email) {
        Team team = getManagedTeam(email);
        return paymentService.getTeamPaymentSummary(team.getId());
    }

    @Transactional
    public void lockRoster(String email) {
        Team team = getManagedTeam(email);
        team.setRosterLocked(true);
        teamRepository.save(team);
    }

    @Transactional
    public void unlockRoster(String email) {
        Team team = getManagedTeam(email);
        team.setRosterLocked(false);
        teamRepository.save(team);
    }

    @Transactional
    public void confirmJersey(String email, Long playerId) {
        Team team = getManagedTeam(email);

        com.dtached.dtached.model.Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        // Only confirm jersey for your own team's player
        if (player.getTeam() == null || !player.getTeam().getId().equals(team.getId())) {
            throw new IllegalStateException("Player is not on your team");
        }

        player.setJerseyConfirmed(true);
        playerRepository.save(player);
    }

    private Team getManagedTeam(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TeamStaff staff = teamStaffRepository.findByUserId(user.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        return staff.getTeam();
    }

    /**
     * Get a specific team the user manages (multi-team aware).
     */
    public Team getManagedTeam(String email, Long teamId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TeamStaff staff = teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        return staff.getTeam();
    }

    /**
     * Regenerate the team's player invite code (coach action).
     * Old code immediately becomes invalid.
     */
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public String regenerateInviteCode(String email) {
        Team team = getManagedTeam(email);
        String newCode = (team.getName().substring(0, Math.min(4, team.getName().length())).toUpperCase()
                + "-" + UUID.randomUUID().toString().substring(0, 4)).toUpperCase();
        team.setInviteCode(newCode);
        teamRepository.save(team);
        return newCode;
    }

    /**
     * Regenerate a team's tag (admin action).
     * Old tag immediately becomes invalid for joining.
     */
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public String regenerateTeamTag(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
        String newTag = ("DTX-" + com.dtached.dtached.util.TagGenerator.generate().substring(0, 6)).toUpperCase();
        team.setTeamTag(newTag);
        teamRepository.save(team);
        return newTag;
    }

    public TeamDTO getTeamById(String email, Long teamId) {
        TeamDTO dto = teamMapper.toDTO(getManagedTeam(email, teamId));
        enrichRosterDivisions(dto);
        return dto;
    }

    private void enrichRosterDivisions(TeamDTO dto) {
        if (dto.getRoster() == null) return;
        for (PlayerDTO p : dto.getRoster()) {
            var assignments = playerDivisionAssignmentRepository.findByPlayerIdAndStatus(
                    p.getId(), DivisionAssignmentStatus.ACTIVE);
            if (!assignments.isEmpty()) {
                p.setDivisionName(assignments.get(0).getDivision().getName());
            }
        }
    }

    /**
     * Map a Team entity to DTO with full roster and division enrichment.
     * Used by PlayerService for the player's own team endpoint.
     */
    public TeamDTO getTeamWithRoster(Team team) {
        TeamDTO dto = teamMapper.toDTO(team);
        enrichRosterDivisions(dto);
        return dto;
    }

    /**
     * Soft-delete: sets team status to ARCHIVED.
     * Only HEAD_COACH can archive. Admin can restore later.
     */
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public void archiveTeam(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        TeamStaff staff = teamStaffRepository.findByUserId(user.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        if (staff.getRole() != com.dtached.dtached.model.enums.TeamStaffRole.HEAD_COACH) {
            throw new IllegalStateException("Only the Head Coach can archive this team");
        }

        Team team = staff.getTeam();
        team.setStatus("ARCHIVED");
        teamRepository.save(team);
    }

    /**
     * Admin restores an archived team back to APPROVED status.
     */
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public void restoreTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
        if (!"ARCHIVED".equals(team.getStatus())) {
            throw new IllegalStateException("Team is not archived");
        }
        team.setStatus("APPROVED");
        teamRepository.save(team);
    }
}
