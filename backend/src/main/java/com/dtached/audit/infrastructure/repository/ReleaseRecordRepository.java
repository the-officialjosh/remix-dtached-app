package com.dtached.audit.infrastructure.repository;

import com.dtached.audit.domain.entity.ReleaseRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReleaseRecordRepository extends JpaRepository<ReleaseRecord, Long> {
    List<ReleaseRecord> findByPlayerId(Long playerId);
    List<ReleaseRecord> findByTeamId(Long teamId);
}
