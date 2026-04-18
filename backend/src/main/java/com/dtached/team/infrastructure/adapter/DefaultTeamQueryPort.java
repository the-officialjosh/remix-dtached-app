package com.dtached.team.infrastructure.adapter;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.port.TeamQueryPort;
import com.dtached.team.port.TeamSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Default {@link TeamQueryPort} adapter, backed by the existing
 * {@link TeamRepository}.
 *
 * <p>Lives on the team side of the boundary so the repository stays an
 * implementation detail of the team module — consumers never see it.</p>
 */
@Component
@RequiredArgsConstructor
class DefaultTeamQueryPort implements TeamQueryPort {

    private final TeamRepository teamRepository;

    @Override
    public boolean existsById(Long teamId) {
        if (teamId == null) {
            return false;
        }
        return teamRepository.existsById(teamId);
    }

    @Override
    public Optional<TeamSummary> findSummaryById(Long teamId) {
        if (teamId == null) {
            return Optional.empty();
        }
        return teamRepository.findById(teamId).map(DefaultTeamQueryPort::toSummary);
    }

    private static TeamSummary toSummary(Team team) {
        return new TeamSummary(
                team.getId(),
                team.getName(),
                team.getTeamTag(),
                team.getCity(),
                team.getProvinceState(),
                team.getStatus(),
                Boolean.TRUE.equals(team.getRosterLocked()));
    }
}
