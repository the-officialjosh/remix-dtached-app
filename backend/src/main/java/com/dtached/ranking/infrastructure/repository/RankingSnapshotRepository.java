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

    /**
     * Latest snapshot for a scope, narrowed by season when provided. Pass
     * {@code season=null} to ignore the season column (e.g. cross-season
     * lifetime rankings).
     */
    @org.springframework.data.jpa.repository.Query("""
            SELECT s FROM RankingSnapshot s
            WHERE s.scopeType = :scopeType
              AND s.scopeRef  = :scopeRef
              AND ((:season IS NULL) OR s.season = :season)
            ORDER BY s.computedAt DESC
            """)
    java.util.List<RankingSnapshot> findLatestByScope(
            @org.springframework.data.repository.query.Param("scopeType") RankingScopeType scopeType,
            @org.springframework.data.repository.query.Param("scopeRef") String scopeRef,
            @org.springframework.data.repository.query.Param("season") Integer season,
            org.springframework.data.domain.Pageable pageable);
}
