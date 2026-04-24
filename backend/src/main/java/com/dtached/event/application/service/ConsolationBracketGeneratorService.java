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
 * Generates a <strong>consolation (placement) ladder</strong> for the losers
 * of a completed main-bracket quarterfinal or semifinal round.
 *
 * <p>Unlike a single-elimination bracket, a placement ladder keeps every team
 * alive until the final round: each non-final node wires <em>both</em>
 * {@code winnerAdvancesToNode} (higher-placement game) and
 * {@code loserAdvancesToNode} (lower-placement game). The final round is a
 * row of placement games (3rd/4th, 5th/6th, 7th/8th, …) with no further
 * advancement.
 *
 * <p>Layout by placement team count {@code N}:
 * <ul>
 *   <li>{@code N = 2} — a single node deciding 3rd vs 4th.</li>
 *   <li>{@code N = 4} — R1 pairs seeds (1v4, 2v3); R2 has two placement finals
 *       (winners → 3rd/4th, losers → 5th/6th).</li>
 *   <li>{@code N = 8} — R1 pairs 8 losers (1v8…4v5); R2 has 4 nodes
 *       (winners-side and losers-side each split further); R3 has 4 placement
 *       finals (3rd/4th, 5th/6th, 7th/8th, 9th/10th). 12 nodes total.</li>
 * </ul>
 *
 * <p>Seeding order is the caller's responsibility — the team at index 0 is
 * treated as the highest remaining seed. No reseeding happens here.
 *
 * <p>References issue #769 — Tournament v2 B.10.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConsolationBracketGeneratorService {

    private static final Set<Integer> ALLOWED_PLACEMENT_COUNTS = Set.of(2, 4, 8);

    private final BracketRepository bracketRepository;
    private final EventRepository eventRepository;
    private final TeamRepository teamRepository;

    /**
     * Generate and persist a CONSOLATION bracket for the given event.
     *
     * @param eventId           id of the {@link TournamentEvent}
     * @param placementTeamIds  ordered team ids of placement-round participants;
     *                          position 0 is the highest remaining seed
     * @return the persisted {@link Bracket} with its full node tree
     * @throws IllegalArgumentException if count is not 2/4/8, ids contain
     *                                  duplicates or nulls, or any team/event is missing
     * @throws IllegalStateException    if a non-deleted CONSOLATION bracket
     *                                  already exists for the event
     */
    @Transactional
    public Bracket generate(Long eventId, List<Long> placementTeamIds) {
        validateInputs(eventId, placementTeamIds);

        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));

        bracketRepository.findByEventIdAndBracketType(eventId, BracketType.CONSOLATION)
                .ifPresent(b -> {
                    throw new IllegalStateException(
                            "A CONSOLATION bracket already exists for event " + eventId);
                });

        List<Team> seededTeams = loadTeamsInSeedOrder(placementTeamIds);
        int n = seededTeams.size();

        Bracket bracket = Bracket.builder()
                .event(event)
                .bracketType(BracketType.CONSOLATION)
                .build();

        NodeCounter counter = new NodeCounter();
        List<List<BracketNode>> rounds = buildLadder(bracket, n, seededTeams, counter);
        wireLadder(rounds);

        List<BracketNode> allNodes = new ArrayList<>();
        rounds.forEach(allNodes::addAll);
        bracket.setNodes(allNodes);

        log.info("Generated CONSOLATION bracket for event {} with {} placement teams, {} nodes",
                eventId, n, allNodes.size());

        return bracketRepository.save(bracket);
    }

    // ────────────────────────────── validation ──────────────────────────────

    private void validateInputs(Long eventId, List<Long> placementTeamIds) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required");
        }
        if (placementTeamIds == null || placementTeamIds.isEmpty()) {
            throw new IllegalArgumentException("placementTeamIds is required");
        }
        int n = placementTeamIds.size();
        if (!ALLOWED_PLACEMENT_COUNTS.contains(n)) {
            throw new IllegalArgumentException(
                    "placement team count must be one of " + ALLOWED_PLACEMENT_COUNTS
                            + " (got " + n + ")");
        }
        if (placementTeamIds.stream().anyMatch(id -> id == null)) {
            throw new IllegalArgumentException("placementTeamIds must not contain null");
        }
        if (new HashSet<>(placementTeamIds).size() != n) {
            throw new IllegalArgumentException("placementTeamIds contains duplicates");
        }
    }

    private List<Team> loadTeamsInSeedOrder(List<Long> placementTeamIds) {
        Map<Long, Team> byId = teamRepository.findAllById(placementTeamIds).stream()
                .collect(Collectors.toMap(Team::getId, t -> t));
        if (byId.size() != placementTeamIds.size()) {
            Set<Long> missing = new HashSet<>(placementTeamIds);
            missing.removeAll(byId.keySet());
            throw new IllegalArgumentException("Teams not found: " + missing);
        }
        return placementTeamIds.stream().map(byId::get).collect(Collectors.toList());
    }

    // ───────────────────────────── ladder build ─────────────────────────────

    /**
     * Build the ladder's round/node skeleton and seed round 1 with the paired
     * teams. Later rounds are created empty (no team ids, no seeds) — their
     * occupants resolve as games are played and advancement is applied.
     */
    private List<List<BracketNode>> buildLadder(
            Bracket bracket, int n, List<Team> seededTeams, NodeCounter counter) {

        if (n == 2) {
            // Single round with one node — 3rd-place game.
            BracketNode node = newNode(bracket, 1, 1, counter);
            node.setHomeTeam(seededTeams.get(0));
            node.setAwayTeam(seededTeams.get(1));
            node.setSeedHome(1);
            node.setSeedAway(2);
            return List.of(List.of(node));
        }

        // For N = 4 or 8:
        //   number of rounds = log2(N)
        //   round 1:              N/2 nodes (paired by seed: 1 v N, 2 v N-1, …)
        //   rounds 2..(r-1):      N/2 nodes (same count every intermediate round —
        //                         winners halve, losers halve, 2 × N/4 = N/2)
        //   final round:          N/2 placement games (3rd/4th, 5th/6th, …)
        int totalRounds = Integer.numberOfTrailingZeros(n); // log2(N) for N = 2^k
        int perRound = n / 2;

        List<List<BracketNode>> rounds = new ArrayList<>(totalRounds);
        for (int r = 1; r <= totalRounds; r++) {
            List<BracketNode> round = new ArrayList<>(perRound);
            for (int p = 1; p <= perRound; p++) {
                round.add(newNode(bracket, r, p, counter));
            }
            rounds.add(round);
        }

        // Seed round 1: position p pairs seed p with seed (N + 1 - p).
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

        return rounds;
    }

    // ───────────────────────────── ladder wiring ─────────────────────────────

    /**
     * Wire winner/loser advancement for each non-final round.
     *
     * <p>The ladder is a binary tree layered on top of a binary tree: at every
     * round, teams split between a <em>winners sub-ladder</em> (higher
     * placements) and a <em>losers sub-ladder</em> (lower placements).
     *
     * <p>Pairing step doubles each round. For round {@code r → r+1}:
     * <ul>
     *   <li>{@code r = 1}: step = 1. Pair adjacent nodes (positions 1&2,
     *       3&4, …). Every N=4/N=8 R1 pair is a single upstream bracket
     *       pair whose winners meet in the winner-side-R2 game and whose
     *       losers meet in the loser-side-R2 game.</li>
     *   <li>{@code r = 2} (only N=8): step = 2. Pair positions 1&3
     *       (big-winners sub-ladder) and 2&4 (big-losers sub-ladder), each
     *       feeding their own pair of R3 placement finals.</li>
     * </ul>
     *
     * <p>For round {@code r → r+1} with step {@code s = 2^(r-1)}, iterate
     * {@code base} over positions where {@code (base / s) % 2 == 0} — that is,
     * the first {@code s} of each block of {@code 2s}. Each such base pairs
     * with {@code base + s}, and the pair feeds the next-round nodes at
     * {@code base} (winner-side) and {@code base + s} (loser-side).
     */
    private void wireLadder(List<List<BracketNode>> rounds) {
        int totalRounds = rounds.size();
        for (int r = 1; r < totalRounds; r++) {
            List<BracketNode> current = rounds.get(r - 1);
            List<BracketNode> next = rounds.get(r);

            int step = 1 << (r - 1); // 2^(r-1)
            int size = current.size();
            for (int base = 0; base < size; base++) {
                // Skip "second-half" positions of each block of 2s — those are
                // the partners picked up below as (base + step).
                if (((base / step) & 1) == 1) {
                    continue;
                }
                BracketNode a = current.get(base);
                BracketNode b = current.get(base + step);
                BracketNode winnerGame = next.get(base);           // higher placement
                BracketNode loserGame = next.get(base + step);      // lower placement

                a.setWinnerAdvancesToNode(winnerGame);
                b.setWinnerAdvancesToNode(winnerGame);
                a.setLoserAdvancesToNode(loserGame);
                b.setLoserAdvancesToNode(loserGame);
            }
        }
        // Final round nodes have no advancement — they are the placement finals.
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

        int next() {
            return ++value;
        }
    }
}
