package com.dtached.ranking.application.service;

import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.ranking.api.request.ComputeRankingRequest;
import com.dtached.ranking.api.response.RankingExplanation;
import com.dtached.ranking.domain.entity.RankingEntry;
import com.dtached.ranking.domain.entity.RankingSnapshot;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.ranking.infrastructure.repository.RankingSnapshotRepository;
import com.dtached.team.domain.entity.Team;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Unit-level test for the {@link RankingComputeService} sorting and
 * explanation-JSON contract. Plan F.2 (issue #750) — guards the team-ranking
 * compute against accidental tie-break flips and silent explanation drops.
 */
@ExtendWith(MockitoExtension.class)
class RankingComputeServiceTest {

    @Mock private StandingsEntryRepository standingsEntryRepository;
    @Mock private RankingSnapshotRepository rankingSnapshotRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks private RankingComputeService service;

    @BeforeEach
    void wireRealMapper() {
        // @InjectMocks injects @Mock fields, but ObjectMapper is real here —
        // explanation serialization is part of the contract under test.
        service = new RankingComputeService(
                standingsEntryRepository, rankingSnapshotRepository, objectMapper);
    }

    @Test
    void computeTeamRankings_sortsByPointsThenPointDifferential_andWritesExplanation() {
        Team a = team(1L, "Alpha");
        Team b = team(2L, "Bravo");
        Team c = team(3L, "Charlie");

        StandingsEntry topByPoints = entry(a, /*pts*/ 9, /*pd*/ 5, 3, 1, 0);
        StandingsEntry tieOnPointsHigherPd = entry(b, /*pts*/ 6, /*pd*/ 20, 2, 1, 0);
        StandingsEntry tieOnPointsLowerPd = entry(c, /*pts*/ 6, /*pd*/ -3, 2, 2, 0);

        when(standingsEntryRepository.findByEventId(42L))
                .thenReturn(List.of(tieOnPointsLowerPd, topByPoints, tieOnPointsHigherPd));
        when(rankingSnapshotRepository.save(any(RankingSnapshot.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ComputeRankingRequest req = new ComputeRankingRequest();
        req.setScopeType(RankingScopeType.EVENT);
        req.setScopeRef("42");
        req.setSeason(2026);

        RankingSnapshot snapshot = service.computeTeamRankings(req);

        ArgumentCaptor<RankingSnapshot> captor = ArgumentCaptor.forClass(RankingSnapshot.class);
        org.mockito.Mockito.verify(rankingSnapshotRepository).save(captor.capture());
        List<RankingEntry> entries = captor.getValue().getEntries();

        assertThat(entries).hasSize(3);
        // Highest points first
        assertThat(entries.get(0).getRank()).isEqualTo(1);
        assertThat(entries.get(0).getSubjectId()).isEqualTo(1L);
        // Tie on points → higher PD wins
        assertThat(entries.get(1).getRank()).isEqualTo(2);
        assertThat(entries.get(1).getSubjectId()).isEqualTo(2L);
        // Lower PD on tie
        assertThat(entries.get(2).getRank()).isEqualTo(3);
        assertThat(entries.get(2).getSubjectId()).isEqualTo(3L);

        // Subject type is TEAM, score is pts + 0.1*pd
        assertThat(entries.get(0).getSubjectType()).isEqualTo(RankingSubjectType.TEAM);
        assertThat(entries.get(0).getScore()).isEqualByComparingTo(new BigDecimal("9.50"));
        assertThat(entries.get(1).getScore()).isEqualByComparingTo(new BigDecimal("8.00"));

        // Explanation is structured JSON with the two factors and a summary
        RankingExplanation explanation = readExplanation(entries.get(0).getExplanationJson());
        assertThat(explanation.getSummary()).contains("9 pts").contains("3-1-0").contains("+5 PD");
        assertThat(explanation.getFactors()).extracting(RankingExplanation.Factor::getName)
                .containsExactly("POINTS", "POINT_DIFF");

        // Snapshot returned and metadata propagated
        assertThat(snapshot.getScopeType()).isEqualTo(RankingScopeType.EVENT);
        assertThat(snapshot.getSeason()).isEqualTo(2026);
        assertThat(snapshot.getComputedAt()).isNotNull();
    }

    @Test
    void computeTeamRankings_divisionScopeRequiresDivisionId() {
        ComputeRankingRequest req = new ComputeRankingRequest();
        req.setScopeType(RankingScopeType.DIVISION);
        req.setScopeRef("42");

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> service.computeTeamRankings(req));
    }

    @Test
    void computeTeamRankings_rejectsUnsupportedScope() {
        ComputeRankingRequest req = new ComputeRankingRequest();
        req.setScopeType(RankingScopeType.SPORT_FORMAT);
        req.setScopeRef("ALL");

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> service.computeTeamRankings(req));
    }

    private RankingExplanation readExplanation(String json) {
        try {
            return objectMapper.readValue(json, RankingExplanation.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Team team(Long id, String name) {
        return Team.builder().id(id).name(name).build();
    }

    private static StandingsEntry entry(Team team, int pts, int pd, int w, int l, int t) {
        return StandingsEntry.builder()
                .team(team)
                .pts(pts)
                .pd(pd)
                .w(w)
                .l(l)
                .t(t)
                .pf(0)
                .pa(0)
                .gp(w + l + t)
                .build();
    }
}
