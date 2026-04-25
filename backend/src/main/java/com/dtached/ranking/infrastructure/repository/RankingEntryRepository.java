package com.dtached.ranking.infrastructure.repository;

import com.dtached.ranking.domain.entity.RankingEntry;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RankingEntryRepository extends JpaRepository<RankingEntry, Long> {
    List<RankingEntry> findBySnapshotIdOrderByRankAsc(Long snapshotId);
    
    List<RankingEntry> findBySubjectTypeAndSubjectIdOrderByCreatedAtDesc(RankingSubjectType subjectType, Long subjectId);
}
