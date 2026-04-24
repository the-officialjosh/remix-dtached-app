package com.dtached.ranking.infrastructure.repository;

import com.dtached.ranking.domain.entity.RankingSnapshot;
import com.dtached.ranking.domain.enums.RankingScopeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RankingSnapshotRepository extends JpaRepository<RankingSnapshot, Long> {
    Optional<RankingSnapshot> findByScopeTypeAndScopeRefAndSeason(RankingScopeType scopeType, String scopeRef, Integer season);
    
    Optional<RankingSnapshot> findTopByScopeTypeAndScopeRefOrderByComputedAtDesc(RankingScopeType scopeType, String scopeRef);
}
