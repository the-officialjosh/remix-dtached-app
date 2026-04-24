package com.dtached.ranking.infrastructure.repository;

import com.dtached.ranking.domain.entity.RankingOverride;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RankingOverrideRepository extends JpaRepository<RankingOverride, Long> {

    /**
     * All active overrides in scope — used by {@code RankingService} to apply
     * on top of a snapshot. {@code season} is null-safe: overrides created
     * without a season match snapshot queries without a season, and vice versa.
     */
    @Query("""
            SELECT o FROM RankingOverride o
            WHERE o.scopeType = :scopeType
              AND o.scopeRef = :scopeRef
              AND ((:season IS NULL AND o.season IS NULL) OR o.season = :season)
            """)
    List<RankingOverride> findActiveInScope(
            @Param("scopeType") RankingScopeType scopeType,
            @Param("scopeRef") String scopeRef,
            @Param("season") Integer season);

    /** Look up an existing override for upsert semantics on the admin create call. */
    @Query("""
            SELECT o FROM RankingOverride o
            WHERE o.scopeType = :scopeType
              AND o.scopeRef = :scopeRef
              AND ((:season IS NULL AND o.season IS NULL) OR o.season = :season)
              AND o.subjectType = :subjectType
              AND o.subjectId = :subjectId
            """)
    Optional<RankingOverride> findActiveForSubject(
            @Param("scopeType") RankingScopeType scopeType,
            @Param("scopeRef") String scopeRef,
            @Param("season") Integer season,
            @Param("subjectType") RankingSubjectType subjectType,
            @Param("subjectId") Long subjectId);
}
