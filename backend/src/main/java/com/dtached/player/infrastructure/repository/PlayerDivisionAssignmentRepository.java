package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.PlayerDivisionAssignment;
import com.dtached.shared.domain.enums.DivisionAssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PlayerDivisionAssignmentRepository extends JpaRepository<PlayerDivisionAssignment, Long> {
    List<PlayerDivisionAssignment> findByPlayerId(Long playerId);
    List<PlayerDivisionAssignment> findByPlayerIdAndStatus(Long playerId, DivisionAssignmentStatus status);

    /** Batch-load assignments for many players filtered by status (getPlayerTeams N+1 fix). */
    List<PlayerDivisionAssignment> findByPlayerIdInAndStatus(Collection<Long> playerIds, DivisionAssignmentStatus status);
    List<PlayerDivisionAssignment> findByDivisionId(Long divisionId);
    boolean existsByPlayerIdAndDivisionId(Long playerId, Long divisionId);
    void deleteByDivisionId(Long divisionId);
}
