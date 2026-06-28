package com.dtached.admin.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.admin.api.request.AdminTeamUpsertRequest;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.infrastructure.mapper.TeamMapper;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.shared.util.TagGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.dtached.team.application.service.TeamDivisionAssignmentService;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminTeamService {

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final TeamMapper teamMapper;
    private final AuditService auditService;
    private final TeamDivisionAssignmentService teamDivisionAssignmentService;

    @Transactional(readOnly = true)
    public List<TeamDTO> getAllTeams() {
        return teamMapper.toDTOList(teamRepository.findAll());
    }

    @Transactional
    public TeamDTO createTeam(AdminTeamUpsertRequest data) {
        Team team = Team.builder()
                .name(requireText(data.getName(), "Team name"))
                .type(defaultText(data.getType(), "7v7"))
                .city(blankToNull(data.getCity()))
                .provinceState(blankToNull(data.getProvinceState()))
                .bio(blankToNull(data.getBio()))
                .logoUrl(blankToNull(data.getLogoUrl()))
                .bannerUrl(blankToNull(data.getBannerUrl()))
                .status("APPROVED")
                .teamTag(TagGenerator.generate())
                .build();

        Team saved = teamRepository.save(team);
        teamDivisionAssignmentService.createDivision(saved.getId(), "Elite", null);
        auditService.logAction("TEAMS", saved.getId(), "CREATE", null, null,
                "Admin created team: " + saved.getName());
        return teamMapper.toDTO(saved);
    }

    @Transactional
    public TeamDTO approveTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        team.setStatus("APPROVED");

        if (team.getTeamTag() == null || team.getTeamTag().isBlank()) {
            team.setTeamTag(TagGenerator.generate());
        }

        teamRepository.save(team);
        auditService.logAction("TEAMS", teamId, "APPROVE", null, null,
                "Admin approved team: " + team.getName());
        return teamMapper.toDTO(team);
    }

    @Transactional
    public TeamDTO updateTeam(Long teamId, AdminTeamUpsertRequest data) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (data.getName() != null && !data.getName().isBlank()) team.setName(data.getName().trim());
        if (data.getType() != null && !data.getType().isBlank()) team.setType(data.getType().trim());
        if (data.getCity() != null) team.setCity(blankToNull(data.getCity()));
        if (data.getProvinceState() != null) team.setProvinceState(blankToNull(data.getProvinceState()));
        if (data.getBio() != null) team.setBio(blankToNull(data.getBio()));
        if (data.getLogoUrl() != null) team.setLogoUrl(blankToNull(data.getLogoUrl()));
        if (data.getBannerUrl() != null) team.setBannerUrl(blankToNull(data.getBannerUrl()));

        TeamDTO result = teamMapper.toDTO(teamRepository.save(team));
        auditService.logAction("TEAMS", teamId, "UPDATE", null, null,
                "Admin updated team: " + team.getName());
        return result;
    }

    @Transactional
    public TeamDTO rejectTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        team.setStatus("REJECTED");
        teamRepository.save(team);
        auditService.logAction("TEAMS", teamId, "REJECT", null, null,
                "Admin rejected team: " + team.getName());
        return teamMapper.toDTO(team);
    }

    @Transactional
    public void deleteTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));
        String teamName = team.getName();
        // Remove staff links
        teamStaffRepository.findByTeamId(teamId).forEach(teamStaffRepository::delete);
        // Unlink players from team
        playerRepository.findByTeamId(teamId).forEach(p -> {
            p.setTeam(null);
            p.setStatus("FREE_AGENT");
            playerRepository.save(p);
        });
        teamRepository.delete(team);
        auditService.logAction("TEAMS", teamId, "DELETE", null, null,
                "Admin deleted team: " + teamName);
        log.info("🗑️ TEAM DELETED: {} (id={})", teamName, teamId);
    }

    /**
     * Remove a staff member from a team, guarding that the staff member belongs to
     * the specified team.
     *
     * @return null if staff belongs to the team and was deleted; throws otherwise
     * @throws IllegalArgumentException if the staff record doesn't belong to teamId
     */
    @Transactional
    public void removeTeamStaff(Long teamId, Long staffId) {
        TeamStaff target = teamStaffRepository.findById(staffId)
                .orElseThrow(() -> new RuntimeException("Staff not found"));
        if (!target.getTeam().getId().equals(teamId)) {
            throw new IllegalArgumentException("Staff not on this team");
        }
        teamStaffRepository.delete(target);
    }

    private String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value.trim();
    }

    private String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
