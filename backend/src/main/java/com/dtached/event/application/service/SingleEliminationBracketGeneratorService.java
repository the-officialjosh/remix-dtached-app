package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.repository.BracketRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Generates a single-elimination bracket for a tournament event.
 *
 * <p>V1 constraints:
 * <ul>
 *   <li>Team count must be a power of two — 2, 4, 8, or 16.</li>
 *   <li>Seeding pairing is "1 vs N, 2 vs N-1, ..." in round 1. Classic
 *       distributed bracket placement (1-vs-16, 8-vs-9, 4-vs-13, ...) can be
 *       layered on in a later issue.</li>
 * </ul>
 *
 * <p>Shape for {@code N = 2^k} teams:
 * <ul>
 *   <li>{@code k} rounds; round {@code r} has {@code N / 2^r} nodes.</li>
 *   <li>Each non-final node's winner advances to the next round; loser is
 *       eliminated.</li>
 * </ul>
 *
 * <p>Issue #760 — Tournament v2 B.8.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SingleEliminationBracketGeneratorService {

    private static final Set<Integer> ALLOWED_TEAM_COUNTS = Set.of(2, 4, 8, 16);

    private final BracketRepository bracketRepository;
    private final EventRepository   eventRepository;
    private final TeamRepository    teamRepository;

    /**
     * Generate and persist a single-elimination bracket for the given event.
     *
     * @param eventId        id of the {@link TournamentEvent}
     * @param seededTeamIds  ordered seeded team ids; seed 1 is index 0
     * @return the persisted {@link Bracket} with its full node tree
     * @throws IllegalArgumentException if team count is not 2/4/8/16, ids contain
     *                                  duplicates, or any team/event is missing
     * @throws IllegalStateException    if a non-deleted SINGLE_ELIM bracket
     *                                  already exists for the event
     */
    @Transactional
    public Bracket generate(Long eventId, List<Long> seededTeamIds) {
        validateInputs(eventId, seededTeamIds);

        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));

        bracketRepository.findByEventIdAndBracketType(eventId, BracketType.SINGLE_ELIM)
                .ifPresent(b -> {
                    throw new IllegalStateException(
                            "A SINGLE_ELIM bracket already exists for event " + eventId);
                });

        List<Team> seededTeams = loadTeamsInSeedOrder(seededTeamIds);
        int n = seededTeams.size();
        int k = Integer.numberOfTrailingZeros(n); // log2(n) for n = 2^k

        Bracket bracket = Bracket.builder()
                .event(event)
                .bracketType(BracketType.SINGLE_ELIM)
                .build();

        NodeCounter counter = new NodeCounter();

        // 1. Build all rounds.
        List<List<BracketNode>> rounds = new ArrayList<>(k);
        for (int r = 1; r <= k; r++) {
            int nodesInRound = n / (1 << r); // n / 2^r
            List<BracketNode> round = new ArrayList<>(nodesInRound);
            for (int p = 1; p <= nodesInRound; p++) {
                round.add(newNode(bracket, r, p, counter));
            }
            rounds.add(round);
        }

        // 2. Seed round 1: node p pairs seed p with seed (n + 1 - p).
        List<BracketNode> round1 = rounds.get(0);
        for (int p = 1; p <= round1.size(); p++) {
            BracketNode node = round1.get(p - 1);
            int homeSeed = p;
            int awaySeed = n + 1 - p;
            node.setHomeTeam(seededTeams.get(homeSeed - 1));
            node.setAwayTeam(seededTeams.get(awaySeed - 1));
            node.setSeedHome(homeSeed);
            node.setSeedAway(awaySeed);
        }

        // 3. Wire winnerAdvancesToNode. Final round has no advancement.
        for (int r = 1; r < k; r++) {
            List<BracketNode> round = rounds.get(r - 1);
            List<BracketNode> next  = rounds.get(r);
            for (int p = 1; p <= round.size(); p++) {
                BracketNode node = round.get(p - 1);
                // Two round-r nodes feed one round-(r+1) node: next position = ceil(p/2).
                BracketNode target = next.get((p - 1) / 2);
                node.setWinnerAdvancesToNode(target);
                // Losers are eliminated — loserAdvancesToNode stays null.
            }
        }

        List<BracketNode> allNodes = new ArrayList<>();
        rounds.forEach(allNodes::addAll);
        bracket.setNodes(allNodes);

        log.info("Generated SINGLE_ELIM bracket for event {} with {} teams, {} nodes",
                eventId, n, allNodes.size());

        return bracketRepository.save(bracket);
    }

    // ────────────────────────────── validation ──────────────────────────────

    private void validateInputs(Long eventId, List<Long> seededTeamIds) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required");
        }
        if (seededTeamIds == null || seededTeamIds.isEmpty()) {
            throw new IllegalArgumentException("seededTeamIds is required");
        }
        int n = seededTeamIds.size();
        if (!ALLOWED_TEAM_COUNTS.contains(n)) {
            throw new IllegalArgumentException(
                    "team count must be one of " + ALLOWED_TEAM_COUNTS + " (got " + n + ")");
        }
        if (new HashSet<>(seededTeamIds).size() != n) {
            throw new IllegalArgumentException("seededTeamIds contains duplicates");
        }
        if (seededTeamIds.stream().anyMatch(id -> id == null)) {
            throw new IllegalArgumentException("seededTeamIds must not contain null");
        }
    }

    private List<Team> loadTeamsInSeedOrder(List<Long> seededTeamIds) {
        Map<Long, Team> byId = teamRepository.findAllById(seededTeamIds).stream()
                .collect(Collectors.toMap(Team::getId, t -> t));
        if (byId.size() != seededTeamIds.size()) {
            Set<Long> missing = new HashSet<>(seededTeamIds);
            missing.removeAll(byId.keySet());
            throw new IllegalArgumentException("Teams not found: " + missing);
        }
        return seededTeamIds.stream().map(byId::get).collect(Collectors.toList());
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private BracketNode newNode(Bracket bracket, int round, int positionInRound, NodeCounter counter) {
        return BracketNode.builder()
                .bracket(bracket)
                .nodeNumber(counter.next())
                .round(round)
                .positionInRound(positionInRound)
                .build();
    }

    /** Sequential node-number allocator. */
    private static final class NodeCounter {
        private int value = 0;
        int next() { return ++value; }
    }
}
