package com.dtached.ranking.infrastructure.repository;

import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.ranking.domain.entity.RankingEntry;
import com.dtached.ranking.domain.entity.RankingSnapshot;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link DataJpaTest} for {@link RankingSnapshotRepository} and {@link RankingEntryRepository}.
 *
 * <p>Validates finder methods for snapshot queries and entry lookups. Tests use H2 in-memory
 * database (Flyway disabled) so Hibernate DDL generation works; the production migration (V89)
 * uses PostgreSQL-only syntax (JSONB, CHECK constraints) that H2 rejects.
 *
 * <p>References issue #743 — Tournament v2 F.1.
 */
@DataJpaTest
@TestPropertySource(properties = {
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RankingSnapshotRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private RankingSnapshotRepository rankingSnapshotRepository;

    @Autowired
    private RankingEntryRepository rankingEntryRepository;

    @Test
    void testFindByScopeTypeAndScopeRefAndSeason() {
        // Arrange
        RankingSnapshot snapshot = RankingSnapshot.builder()
            .scopeType(RankingScopeType.SEASON)
            .scopeRef("season-2024")
            .season(2024)
            .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
            .computedAt(LocalDateTime.now())
            .build();
        
        entityManager.persistAndFlush(snapshot);

        // Act
        Optional<RankingSnapshot> found = rankingSnapshotRepository
            .findByScopeTypeAndScopeRefAndSeason(RankingScopeType.SEASON, "season-2024", 2024);

        // Assert
        assertTrue(found.isPresent());
        assertEquals(snapshot.getId(), found.get().getId());
        assertEquals(RankingScopeType.SEASON, found.get().getScopeType());
        assertEquals("season-2024", found.get().getScopeRef());
        assertEquals(2024, found.get().getSeason());
    }

    @Test
    void testFindTopByScopeTypeAndScopeRefOrderByComputedAtDesc() {
        // Arrange
        LocalDateTime now = LocalDateTime.now();
        
        RankingSnapshot snapshot1 = RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("event-123")
            .computedAt(now.minusHours(2))
            .build();
        
        RankingSnapshot snapshot2 = RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("event-123")
            .computedAt(now)
            .build();
        
        entityManager.persistAndFlush(snapshot1);
        entityManager.persistAndFlush(snapshot2);

        // Act
        Optional<RankingSnapshot> found = rankingSnapshotRepository
            .findTopByScopeTypeAndScopeRefOrderByComputedAtDesc(RankingScopeType.EVENT, "event-123");

        // Assert
        assertTrue(found.isPresent());
        assertEquals(snapshot2.getId(), found.get().getId());
        assertEquals(now, found.get().getComputedAt());
    }

    @Test
    void testFindBySnapshotIdOrderByRankAsc() {
        // Arrange
        RankingSnapshot snapshot = RankingSnapshot.builder()
            .scopeType(RankingScopeType.DIVISION)
            .scopeRef("div-456")
            .computedAt(LocalDateTime.now())
            .build();
        
        RankingEntry entry1 = RankingEntry.builder()
            .snapshot(snapshot)
            .subjectType(RankingSubjectType.PLAYER)
            .subjectId(1L)
            .rank(2)
            .score(new BigDecimal("85.50"))
            .explanationJson("{\"games\": 5, \"touchdowns\": 3}")
            .build();
        
        RankingEntry entry2 = RankingEntry.builder()
            .snapshot(snapshot)
            .subjectType(RankingSubjectType.PLAYER)
            .subjectId(2L)
            .rank(1)
            .score(new BigDecimal("92.00"))
            .explanationJson("{\"games\": 6, \"touchdowns\": 4}")
            .build();
        
        snapshot.getEntries().add(entry1);
        snapshot.getEntries().add(entry2);
        
        entityManager.persistAndFlush(snapshot);

        // Act
        List<RankingEntry> found = rankingEntryRepository.findBySnapshotIdOrderByRankAsc(snapshot.getId());

        // Assert
        assertEquals(2, found.size());
        assertEquals(1, found.get(0).getRank());
        assertEquals(2, found.get(1).getRank());
        assertEquals(2L, found.get(0).getSubjectId());
        assertEquals(1L, found.get(1).getSubjectId());
    }

    @Test
    void findLatestByScope_returnsMostRecentForScopeWithSeasonFilter() {
        // F.2 (issue #750) — public ranking page reads through this query;
        // a regression dropping ORDER BY computed_at DESC would silently
        // surface stale rankings.
        RankingSnapshot older = RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("42")
            .season(2026)
            .computedAt(LocalDateTime.now().minusDays(2))
            .build();
        RankingSnapshot newer = RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("42")
            .season(2026)
            .computedAt(LocalDateTime.now().minusHours(1))
            .build();
        entityManager.persist(older);
        entityManager.persist(newer);
        entityManager.flush();
        entityManager.clear();

        List<RankingSnapshot> hits = rankingSnapshotRepository.findLatestByScope(
            RankingScopeType.EVENT, "42", 2026, PageRequest.of(0, 1));

        assertEquals(1, hits.size());
        assertEquals(newer.getId(), hits.get(0).getId());
    }

    @Test
    void findLatestByScope_ignoresSeasonWhenNullPassed() {
        RankingSnapshot s1 = RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("42")
            .season(2025)
            .computedAt(LocalDateTime.now().minusDays(1))
            .build();
        RankingSnapshot s2 = RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("42")
            .season(2026)
            .computedAt(LocalDateTime.now())
            .build();
        entityManager.persist(s1);
        entityManager.persist(s2);
        entityManager.flush();

        List<RankingSnapshot> hits = rankingSnapshotRepository.findLatestByScope(
            RankingScopeType.EVENT, "42", null, PageRequest.of(0, 1));

        assertEquals(1, hits.size());
        assertEquals(s2.getId(), hits.get(0).getId());
    }

    @Test
    void findLatestByScope_doesNotMatchOtherScopeRef() {
        entityManager.persistAndFlush(RankingSnapshot.builder()
            .scopeType(RankingScopeType.EVENT)
            .scopeRef("42")
            .computedAt(LocalDateTime.now())
            .build());

        List<RankingSnapshot> hits = rankingSnapshotRepository.findLatestByScope(
            RankingScopeType.EVENT, "999", null, PageRequest.of(0, 1));

        assertTrue(hits.isEmpty());
    }

    @Test
    void testFindBySubjectTypeAndSubjectIdOrderByCreatedAtDesc() {
        // Arrange
        RankingSnapshot snapshot1 = RankingSnapshot.builder()
            .scopeType(RankingScopeType.SPORT_FORMAT)
            .scopeRef("format-7v7")
            .computedAt(LocalDateTime.now().minusHours(1))
            .build();
        
        RankingSnapshot snapshot2 = RankingSnapshot.builder()
            .scopeType(RankingScopeType.SPORT_FORMAT)
            .scopeRef("format-7v7")
            .computedAt(LocalDateTime.now())
            .build();
        
        RankingEntry entry1 = RankingEntry.builder()
            .snapshot(snapshot1)
            .subjectType(RankingSubjectType.TEAM)
            .subjectId(10L)
            .rank(5)
            .score(new BigDecimal("60.00"))
            .build();
        
        RankingEntry entry2 = RankingEntry.builder()
            .snapshot(snapshot2)
            .subjectType(RankingSubjectType.TEAM)
            .subjectId(10L)
            .rank(3)
            .score(new BigDecimal("75.00"))
            .build();
        
        snapshot1.getEntries().add(entry1);
        snapshot2.getEntries().add(entry2);
        
        entityManager.persistAndFlush(snapshot1);
        entityManager.persistAndFlush(snapshot2);

        // Act
        List<RankingEntry> found = rankingEntryRepository
            .findBySubjectTypeAndSubjectIdOrderByCreatedAtDesc(RankingSubjectType.TEAM, 10L);

        // Assert
        assertEquals(2, found.size());
        assertTrue(found.get(0).getCreatedAt().isAfter(found.get(1).getCreatedAt()));
        assertEquals(10L, found.get(0).getSubjectId());
        assertEquals(10L, found.get(1).getSubjectId());
    }
}
