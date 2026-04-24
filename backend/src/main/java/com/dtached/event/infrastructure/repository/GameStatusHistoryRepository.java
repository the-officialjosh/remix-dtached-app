package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.GameStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GameStatusHistoryRepository extends JpaRepository<GameStatusHistory, Long> {
}
