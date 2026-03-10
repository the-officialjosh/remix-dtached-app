package com.dtached.dtached.repository;

import com.dtached.dtached.model.RosterMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RosterMovementRepository extends JpaRepository<RosterMovement, Long> {
    List<RosterMovement> findByPlayerIdOrderByCreatedAtDesc(Long playerId);
    List<RosterMovement> findByTeamIdOrderByCreatedAtDesc(Long teamId);
    List<RosterMovement> findAllByOrderByCreatedAtDesc();
}
