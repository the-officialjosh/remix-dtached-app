package com.dtached.ranking.application.service;

import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.infrastructure.repository.PlayerGameStatRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import com.dtached.ranking.api.request.ComputeRankingRequest;
import com.dtached.ranking.api.response.RankingExplanation;
import com.dtached.ranking.domain.entity.RankingEntry;
import com.dtached.ranking.domain.entity.RankingSnapshot;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.ranking.infrastructure.repository.RankingSnapshotRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes immutable {@link RankingSnapshot} rows from the live standings /
 * stat tables. Plan F.2 (issue #750) — team rankings — and F.3 (issue #755)
 * — player rankings are both produced here so the explanation-JSON shape
 * stays consistent.
 *
 * <p>Each call writes a brand-new snapshot with {@code computed_at = now()};
 * older snapshots are kept in place for audit (the {@code F.1} schema is
 * intentionally append-only). Read-side resolution (see {@link RankingService})
 * picks the snapshot with the most recent {@code computed_at}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RankingComputeService {

    private final StandingsEntryRepository standingsEntryRepository;
    private final RankingSnapshotRepository rankingSnapshotRepository;
    private final PlayerGameStatRepository playerGameStatRepository;
    private final StatDefinitionRepository statDefinitionRepository;
    private final ObjectMapper objectMapper;

    /** Weight applied to point-differential when computing a team score. */
    private static final BigDecimal PD_WEIGHT = new BigDecimal("0.1");

    /**
     * Compute and persist a snapshot of team rankings for the given scope.
     *
     * <p>Inputs: {@link StandingsEntry} rows for the matching event +
     * (optional) division. Output: a new {@link RankingSnapshot} with one
     * {@link RankingEntry} per team, ordered by {@code score} descending,
     * each carrying a structured {@link RankingExplanation}.
     *
     * <p>Score = {@code pts + 0.1 * pd}. Ties broken by {@code pts} desc
     * then {@code pd} desc — so a team with more points always outranks a
     * team with the same score-but-more-PD.
     *
     * @return the newly written snapshot, with its entries pre-loaded
     */
    @Transactional
    public RankingSnapshot computeTeamRankings(ComputeRankingRequest req) {
        List<StandingsEntry> source = loadTeamStandings(req);
        // Sort by points desc, then point differential desc (deterministic
        // tie-break — same teams with same record always get the same rank).
        source.sort(Comparator
                .comparing(StandingsEntry::getPts, Comparator.reverseOrder())
                .thenComparing(StandingsEntry::getPd, Comparator.reverseOrder())
                .thenComparing(s -> s.getTeam().getId()));

        RankingSnapshot snapshot = RankingSnapshot.builder()
                .scopeType(req.getScopeType())
                .scopeRef(req.getScopeRef())
                .season(req.getSeason())
                .sportFormat(req.getSportFormat())
                .computedAt(LocalDateTime.now())
                .entries(new ArrayList<>())
                .build();

        int rank = 1;
        for (StandingsEntry s : source) {
            BigDecimal score = BigDecimal.valueOf(s.getPts())
                    .add(PD_WEIGHT.multiply(BigDecimal.valueOf(s.getPd())));
            RankingExplanation explanation = buildTeamExplanation(s);

            RankingEntry entry = RankingEntry.builder()
                    .snapshot(snapshot)
                    .subjectType(RankingSubjectType.TEAM)
                    .subjectId(s.getTeam().getId())
                    .rank(rank++)
                    .score(score.setScale(2, java.math.RoundingMode.HALF_UP))
                    .explanationJson(serialize(explanation))
                    .build();
            snapshot.getEntries().add(entry);
        }

        return rankingSnapshotRepository.save(snapshot);
    }

    private List<StandingsEntry> loadTeamStandings(ComputeRankingRequest req) {
        // For now compute supports EVENT and DIVISION scope; other scope types
        // are placeholders for future ingestion sources (cross-season, etc.).
        if (req.getScopeType() == RankingScopeType.EVENT) {
            Long eventId = parseLong(req.getScopeRef(), "scopeRef");
            if (req.getDivisionId() != null) {
                return new ArrayList<>(standingsEntryRepository
                        .findByEventIdAndDivisionId(eventId, req.getDivisionId()));
            }
            return new ArrayList<>(standingsEntryRepository.findByEventId(eventId));
        }
        if (req.getScopeType() == RankingScopeType.DIVISION) {
            // scopeRef = eventId for the division-only scope (a division is
            // bound to one event in our schema).
            Long eventId = parseLong(req.getScopeRef(), "scopeRef");
            if (req.getDivisionId() == null) {
                throw new IllegalArgumentException("DIVISION scope requires divisionId");
            }
            return new ArrayList<>(standingsEntryRepository
                    .findByEventIdAndDivisionId(eventId, req.getDivisionId()));
        }
        throw new IllegalArgumentException(
                "Team-ranking compute does not support scope " + req.getScopeType());
    }

    private RankingExplanation buildTeamExplanation(StandingsEntry s) {
        BigDecimal winsContribution = BigDecimal.valueOf(s.getPts());
        BigDecimal pdContribution = PD_WEIGHT
                .multiply(BigDecimal.valueOf(s.getPd()))
                .setScale(2, java.math.RoundingMode.HALF_UP);

        List<RankingExplanation.Factor> factors = List.of(
                RankingExplanation.Factor.builder()
                        .name("POINTS")
                        .label("Standings Points")
                        .weight(BigDecimal.ONE)
                        .value(BigDecimal.valueOf(s.getPts()))
                        .contribution(winsContribution.setScale(2, java.math.RoundingMode.HALF_UP))
                        .build(),
                RankingExplanation.Factor.builder()
                        .name("POINT_DIFF")
                        .label("Point Differential")
                        .weight(PD_WEIGHT)
                        .value(BigDecimal.valueOf(s.getPd()))
                        .contribution(pdContribution)
                        .build()
        );

        String summary = String.format("%d pts · %d-%d-%d · %s%d PD",
                s.getPts(), s.getW(), s.getL(), s.getT(),
                s.getPd() >= 0 ? "+" : "", s.getPd());

        return RankingExplanation.builder()
                .summary(summary)
                .factors(factors)
                .build();
    }

    private String serialize(RankingExplanation explanation) {
        try {
            return objectMapper.writeValueAsString(explanation);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize ranking explanation: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Compute and persist a snapshot of player rankings for the given event.
     *
     * <p>Score = sum of all recorded stat values for the player over the
     * event. The explanation exposes the top-3 stat contributions by label
     * so the public page can render a compact "why" line
     * ({@code 12 TD · 34 CATCH · 6 INT}). Plan F.3 (issue #755).
     *
     * <p>Only {@link RankingScopeType#EVENT} is supported in this commit;
     * F.4 (issue #759) layers cross-event filters on top.
     *
     * @return the newly written snapshot, with its entries pre-loaded
     */
    @Transactional
    public RankingSnapshot computePlayerRankings(ComputeRankingRequest req) {
        if (req.getScopeType() != RankingScopeType.EVENT) {
            throw new IllegalArgumentException(
                    "Player-ranking compute only supports EVENT scope in this release");
        }
        Long eventId = parseLong(req.getScopeRef(), "scopeRef");
        List<Object[]> rows = playerGameStatRepository.sumByEvent(eventId);

        // Stat definition labels — fetched once, reused in every explanation.
        Map<Long, String> statLabels = new HashMap<>();
        for (StatDefinition def : statDefinitionRepository.findAll()) {
            statLabels.put(def.getId(), def.getLabel());
        }

        // Fold the (playerId, statDefId, sum) tuples into per-player buckets.
        Map<Long, Map<Long, Long>> perPlayerBreakdown = new HashMap<>();
        for (Object[] row : rows) {
            Long playerId = ((Number) row[0]).longValue();
            Long statDefId = ((Number) row[1]).longValue();
            long sum = ((Number) row[2]).longValue();
            perPlayerBreakdown
                    .computeIfAbsent(playerId, k -> new HashMap<>())
                    .merge(statDefId, sum, Long::sum);
        }

        // Reduce breakdown to (playerId → total), sort desc, break ties by id.
        List<Map.Entry<Long, Map<Long, Long>>> sorted = new ArrayList<>(perPlayerBreakdown.entrySet());
        sorted.sort(Comparator
                .<Map.Entry<Long, Map<Long, Long>>>comparingLong(
                        e -> -e.getValue().values().stream().mapToLong(Long::longValue).sum())
                .thenComparingLong(Map.Entry::getKey));

        RankingSnapshot snapshot = RankingSnapshot.builder()
                .scopeType(req.getScopeType())
                .scopeRef(req.getScopeRef())
                .season(req.getSeason())
                .sportFormat(req.getSportFormat())
                .computedAt(LocalDateTime.now())
                .entries(new ArrayList<>())
                .build();

        int rank = 1;
        for (Map.Entry<Long, Map<Long, Long>> e : sorted) {
            Long playerId = e.getKey();
            Map<Long, Long> breakdown = e.getValue();
            long total = breakdown.values().stream().mapToLong(Long::longValue).sum();

            RankingExplanation explanation = buildPlayerExplanation(breakdown, statLabels);

            RankingEntry entry = RankingEntry.builder()
                    .snapshot(snapshot)
                    .subjectType(RankingSubjectType.PLAYER)
                    .subjectId(playerId)
                    .rank(rank++)
                    .score(BigDecimal.valueOf(total).setScale(2, java.math.RoundingMode.HALF_UP))
                    .explanationJson(serialize(explanation))
                    .build();
            snapshot.getEntries().add(entry);
        }

        return rankingSnapshotRepository.save(snapshot);
    }

    private RankingExplanation buildPlayerExplanation(
            Map<Long, Long> breakdown, Map<Long, String> statLabels) {
        // Highest-contribution stats first — clients render the top 3.
        List<Map.Entry<Long, Long>> byContribution = new ArrayList<>(breakdown.entrySet());
        byContribution.sort(Comparator.<Map.Entry<Long, Long>>comparingLong(Map.Entry::getValue)
                .reversed());

        List<RankingExplanation.Factor> factors = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        int shown = 0;
        for (Map.Entry<Long, Long> row : byContribution) {
            String label = statLabels.getOrDefault(row.getKey(), "STAT " + row.getKey());
            BigDecimal value = BigDecimal.valueOf(row.getValue());
            factors.add(RankingExplanation.Factor.builder()
                    .name("STAT_" + row.getKey())
                    .label(label)
                    .weight(BigDecimal.ONE)
                    .value(value)
                    .contribution(value.setScale(2, java.math.RoundingMode.HALF_UP))
                    .build());
            if (shown < 3) {
                if (shown > 0) summary.append(" · ");
                summary.append(row.getValue()).append(" ").append(label);
                shown++;
            }
        }
        if (summary.length() == 0) summary.append("0 stats recorded");

        return RankingExplanation.builder()
                .summary(summary.toString())
                .factors(factors)
                .build();
    }

    private static Long parseLong(String raw, String field) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " must be a numeric id, got: " + raw);
        }
    }
}
