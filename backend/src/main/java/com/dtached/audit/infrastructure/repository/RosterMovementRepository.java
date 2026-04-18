package com.dtached.audit.infrastructure.repository;

import com.dtached.audit.domain.entity.RosterMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RosterMovementRepository extends JpaRepository<RosterMovement, Long> {
    List<RosterMovement> findByPlayerIdOrderByCreatedAtDesc(Long playerId);
    List<RosterMovement> findByTeamIdOrderByCreatedAtDesc(Long teamId);
    List<RosterMovement> findAllByOrderByCreatedAtDesc();
}
