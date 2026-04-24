package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.GameStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GameStatusHistoryRepository extends JpaRepository<GameStatusHistory, Long> {
    /**
     * Load the append-only status transition audit for a game, newest first —
     * drives the public/admin game detail timeline in A.7 (#729).
     */
    List<GameStatusHistory> findByGameIdOrderByCreatedAtDesc(Long gameId);
}
