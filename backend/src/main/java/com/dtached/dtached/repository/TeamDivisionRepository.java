package com.dtached.dtached.repository;

import com.dtached.dtached.model.TeamDivision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TeamDivisionRepository extends JpaRepository<TeamDivision, Long> {
    List<TeamDivision> findByTeamId(Long teamId);
    List<TeamDivision> findByTeamIdAndStatus(Long teamId, String status);
    Optional<TeamDivision> findByPlayerInviteCode(String playerInviteCode);
    Optional<TeamDivision> findByCoachInviteCode(String coachInviteCode);
}
