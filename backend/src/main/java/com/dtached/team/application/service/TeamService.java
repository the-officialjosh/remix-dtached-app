package com.dtached.team.application.service;

import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.api.request.UpdateTeamRequest;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.dtached.auth.application.service.UserService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.infrastructure.mapper.StaffMapper;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.media.application.service.StorageService;
import com.dtached.player.application.service.PlayerService;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerDivisionAssignmentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

@Service
@RequiredArgsConstructor
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;
    private final TeamMapper teamMapper;
    private final PaymentQueryService paymentQueryService;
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

    // "teams" is keyed by team type (e.g. "7v7"). The type is only known after loading
    // the team entity inside the method body — it is not available as a SpEL key
    // expression argument here. allEntries=true is therefore unavoidable for this cache.
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public TeamDTO updateMyTeam(String email, UpdateTeamRequest request) {
        Team team = getManagedTeam(email);

        if (request.getName() != null && !request.getName().isBlank()) {
            team.setName(request.getName().trim());
        }
        if (request.getBio() != null) {
            team.setBio(!request.getBio().isBlank() ? request.getBio().trim() : null);
        }
        if (request.getCity() != null) {
            team.setCity(!request.getCity().isBlank() ? request.getCity().trim() : null);
        }
        if (request.getProvinceState() != null) {
            team.setProvinceState(!request.getProvinceState().isBlank() ? request.getProvinceState().trim() : null);
        }
        if (request.getLogoUrl() != null) {
            // Delete old logo from bucket if it was a bucket file
            String oldLogo = team.getLogoUrl();
            if (oldLogo != null && oldLogo.contains("/api/files/")) {
                String key = oldLogo.substring(oldLogo.indexOf("/api/files/") + "/api/files/".length());
                storageService.deleteFile(key);
            }
            team.setLogoUrl(!request.getLogoUrl().isBlank() ? request.getLogoUrl() : null);
        }

        return teamMapper.toDTO(teamRepository.save(team));
    }

    public java.util.Map<String, Object> getMyTeamPaymentSummary(String email, Long teamId) {
        Team team = teamId == null ? getManagedTeam(email) : getManagedTeam(email, teamId);
        return paymentQueryService.getTeamPaymentSummary(team.getId());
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

        com.dtached.player.domain.entity.Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        // Only confirm jersey for your own team's player
        if (player.getTeam() == null || !player.getTeam().getId().equals(team.getId())) {
            throw new IllegalStateException("Player is not on your team");
        }

        player.setJerseyConfirmed(true);
        playerRepository.save(player);
    }

    private Team getManagedTeam(String email) {
        User user = userService.findByEmail(email);

        TeamStaff staff = teamStaffRepository.findByUserId(user.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        return staff.getTeam();
    }

    /**
     * Get a specific team the user manages (multi-team aware).
     */
    public Team getManagedTeam(String email, Long teamId) {
        User user = userService.findByEmail(email);

        TeamStaff staff = teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .orElseThrow(() -> new RuntimeException("You are not staff on this team"));

        return staff.getTeam();
    }

    /**
     * Regenerate a team's tag (admin action).
     * Old tag immediately becomes invalid for joining.
     *
     * <p>allEntries=true: team type is resolved inside the method body after the
     * entity is loaded; it is not available as a SpEL key expression argument.</p>
     */
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public String regenerateTeamTag(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
        String newTag = ("DTX-" + com.dtached.shared.util.TagGenerator.generate().substring(0, 6)).toUpperCase();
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
            // A player can hold more than one ACTIVE assignment, so expose the full set
            // (#962). Sorting makes both the set and the derived single name deterministic —
            // the old get(0) on an unordered list picked an arbitrary division, which hid
            // multi-division players from roster-by-division filters (e.g. U16).
            List<String> names = assignments.stream()
                    .map(a -> a.getDivision().getName())
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .sorted()
                    .toList();
            p.setDivisionNames(names);
            if (!names.isEmpty()) {
                p.setDivisionName(names.get(0));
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
     *
     * <p>allEntries=true: team type is resolved inside the method body after the
     * entity is loaded; it is not available as a SpEL key expression argument.</p>
     */
    @CacheEvict(value = "teams", allEntries = true)
    @Transactional
    public void archiveTeam(String email) {
        User user = userService.findByEmail(email);

        TeamStaff staff = teamStaffRepository.findByUserId(user.getId())
                .stream().findFirst()
                .orElseThrow(() -> new RuntimeException("You are not on any team's staff"));

        if (staff.getRole() != com.dtached.shared.domain.enums.TeamStaffRole.HEAD_COACH) {
            throw new IllegalStateException("Only the Head Coach can archive this team");
        }

        Team team = staff.getTeam();
        team.setStatus("ARCHIVED");
        teamRepository.save(team);
    }

    /**
     * Admin restores an archived team back to APPROVED status.
     *
     * <p>allEntries=true: team type is resolved inside the method body after the
     * entity is loaded; it is not available as a SpEL key expression argument.</p>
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

    /** Total team count — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countAll() {
        return teamRepository.count();
    }

    /** Count of teams with a given status — used by dashboard aggregations. */
    @Transactional(readOnly = true)
    public long countByStatus(String status) {
        return teamRepository.countByStatus(status);
    }

    /**
     * Returns all team entities for staff/admin list views.
     * Callers map to their own DTO shape (e.g. StaffTeamDTO via StaffMapper).
     */
    @Transactional(readOnly = true)
    public List<Team> findAll() {
        return teamRepository.findAll();
    }

    /**
     * Load a team entity by id — used by any flow that needs to resolve
     * a team by its primary key (provisioning, staff, media association, etc.).
     */
    @Transactional(readOnly = true)
    public Team findById(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
    }
}
