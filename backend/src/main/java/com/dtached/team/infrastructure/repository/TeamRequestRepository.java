package com.dtached.team.infrastructure.repository;

import com.dtached.team.domain.entity.TeamRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TeamRequestRepository extends JpaRepository<TeamRequest, Long> {
    List<TeamRequest> findByTeamIdAndStatus(Long teamId, String status);
    List<TeamRequest> findByPlayerIdAndStatus(Long playerId, String status);
    List<TeamRequest> findByPlayerId(Long playerId);
    List<TeamRequest> findByTeamId(Long teamId);
    List<TeamRequest> findByStatus(String status);
    List<TeamRequest> findByRequestTypeAndStatus(String requestType, String status);
    List<TeamRequest> findByStatusIn(java.util.Collection<String> statuses);
}
