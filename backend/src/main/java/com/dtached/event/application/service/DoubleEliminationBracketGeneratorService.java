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
 * Generates the complete node tree for a double-elimination bracket (winners
 * bracket + losers bracket + grand final) and persists it as a single
 * {@link Bracket} of type {@link BracketType#DOUBLE_ELIM}.
 *
 * <p>V1 constraints:
 * <ul>
 *   <li>Team count must be a power of two — 4, 8, or 16.</li>
 *   <li>Seeding is the simple "1 vs N, 2 vs N-1, ..." pairing (not the
 *       standard distributed bracket placement used in large tournaments).</li>
 *   <li>No grand-final reset game. If the WB champion loses the grand final,
 *       the LB champion is crowned immediately. A reset-style double
 *       elimination can be layered on in a later issue.</li>
 * </ul>
 *
 * <p>Shape for {@code N = 2^k} teams:
 * <ul>
 *   <li>Winners bracket: {@code k} rounds; round {@code r} has {@code N / 2^r} nodes.</li>
 *   <li>Losers bracket: {@code 2k - 2} rounds. Round 1 receives pairs of WB-round-1
 *       losers; each subsequent even-numbered LB round folds in new WB losers
 *       1:1 with its positions; each subsequent odd-numbered LB round halves
 *       (LB-on-LB advancement only).</li>
 *   <li>Grand final: a single node fed by the WB final winner and the LB final
 *       winner.</li>
 * </ul>
 *
 * <p>References issue #765 — Tournament v2 B.9.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DoubleEliminationBracketGeneratorService {

    private static final Set<Integer> ALLOWED_TEAM_COUNTS = Set.of(4, 8, 16);

    private final BracketRepository bracketRepository;
    private final EventRepository eventRepository;
    private final TeamRepository teamRepository;

    /**
     * Generate and persist a double-elimination bracket for the given event.
     *
     * @param eventId        id of the {@link TournamentEvent}
     * @param seededTeamIds  ordered seeded team ids; seed 1 is index 0
     * @return the persisted {@link Bracket} with its full node tree
     * @throws IllegalArgumentException if team count is not 4/8/16, ids contain
     *                                  duplicates, or any team/event is missing
     * @throws IllegalStateException    if a non-deleted DOUBLE_ELIM bracket
     *                                  already exists for the event
     */
    @Transactional
    public Bracket generate(Long eventId, List<Long> seededTeamIds) {
        validateInputs(eventId, seededTeamIds);

        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));

        bracketRepository.findByEventIdAndBracketType(eventId, BracketType.DOUBLE_ELIM)
                .ifPresent(b -> {
                    throw new IllegalStateException(
                            "A DOUBLE_ELIM bracket already exists for event " + eventId);
                });

        List<Team> seededTeams = loadTeamsInSeedOrder(seededTeamIds);
        int n = seededTeams.size();
        int k = Integer.numberOfTrailingZeros(n); // log2(n) for n = 2^k

        Bracket bracket = Bracket.builder()
                .event(event)
                .bracketType(BracketType.DOUBLE_ELIM)
                .build();

        NodeCounter counter = new NodeCounter();

        // 1. Winners bracket: rounds 1..k
        List<List<BracketNode>> wb = buildWinnersBracket(bracket, k, n, seededTeams, counter);

        // 2. Losers bracket: rounds 1..(2k-2)
        List<List<BracketNode>> lb = buildLosersBracket(bracket, k, counter);

        // 3. Grand final
        BracketNode grandFinal = newNode(bracket, k + (2 * k - 2) + 1, 1, counter);
        // The grand final sits in a logical "round beyond the brackets" — we use
        // the WB-final round number incremented by 1 for display/ordering purposes.

        // 4. Wire WB advancement
        wireWinnersBracket(wb, lb, grandFinal, k);

        // 5. Wire LB advancement
        wireLosersBracket(lb, grandFinal);

        // Collect and attach to bracket
        List<BracketNode> allNodes = new ArrayList<>();
        wb.forEach(allNodes::addAll);
        lb.forEach(allNodes::addAll);
        allNodes.add(grandFinal);
        bracket.setNodes(allNodes);

        log.info("Generated DOUBLE_ELIM bracket for event {} with {} teams, {} nodes",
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
        // Preserve seed order.
        return seededTeamIds.stream().map(byId::get).collect(Collectors.toList());
    }

    // ─────────────────────────── winners bracket ───────────────────────────

    private List<List<BracketNode>> buildWinnersBracket(
            Bracket bracket, int k, int n, List<Team> seededTeams, NodeCounter counter) {
        List<List<BracketNode>> wb = new ArrayList<>();
        for (int r = 1; r <= k; r++) {
            int nodesInRound = n / (1 << r); // n / 2^r
            List<BracketNode> round = new ArrayList<>(nodesInRound);
            for (int p = 1; p <= nodesInRound; p++) {
                BracketNode node = newNode(bracket, r, p, counter);
                round.add(node);
            }
            wb.add(round);
        }
        // Seed WR1 with teams: node p pairs seed p with seed (n + 1 - p).
        List<BracketNode> round1 = wb.get(0);
        for (int p = 1; p <= round1.size(); p++) {
            BracketNode node = round1.get(p - 1);
            int homeSeed = p;
            int awaySeed = n + 1 - p;
            node.setHomeTeam(seededTeams.get(homeSeed - 1));
            node.setAwayTeam(seededTeams.get(awaySeed - 1));
            node.setSeedHome(homeSeed);
            node.setSeedAway(awaySeed);
        }
        return wb;
    }

    // ──────────────────────────── losers bracket ────────────────────────────

    private List<List<BracketNode>> buildLosersBracket(Bracket bracket, int k, NodeCounter counter) {
        int lbRounds = 2 * k - 2;
        List<List<BracketNode>> lb = new ArrayList<>(lbRounds);
        for (int r = 1; r <= lbRounds; r++) {
            int size = lbRoundSize(k, r);
            List<BracketNode> round = new ArrayList<>(size);
            // LB rounds get their own round numbers offset past WB: round = k + r.
            int roundNumber = k + r;
            for (int p = 1; p <= size; p++) {
                round.add(newNode(bracket, roundNumber, p, counter));
            }
            lb.add(round);
        }
        return lb;
    }

    /**
     * Number of nodes in losers-bracket round {@code r} for N = 2^k teams.
     *
     * <ul>
     *   <li>r = 1 → N/4 (= 2^(k-2))</li>
     *   <li>r even → same size as r-1 (folds in a new WB round's losers)</li>
     *   <li>r odd (r ≥ 3) → half of r-1 (LB-on-LB advancement)</li>
     * </ul>
     */
    private int lbRoundSize(int k, int r) {
        if (r == 1) {
            return 1 << (k - 2); // 2^(k-2) = N/4
        }
        if (r % 2 == 0) {
            return lbRoundSize(k, r - 1);
        }
        return lbRoundSize(k, r - 1) / 2;
    }

    // ───────────────────────────── wiring ─────────────────────────────

    private void wireWinnersBracket(
            List<List<BracketNode>> wb, List<List<BracketNode>> lb,
            BracketNode grandFinal, int k) {

        for (int r = 1; r <= k; r++) {
            List<BracketNode> round = wb.get(r - 1);
            for (int p = 1; p <= round.size(); p++) {
                BracketNode node = round.get(p - 1);

                // winner advancement
                if (r < k) {
                    BracketNode next = wb.get(r).get((p - 1) / 2); // next round, position ceil(p/2) - 1
                    node.setWinnerAdvancesToNode(next);
                } else {
                    node.setWinnerAdvancesToNode(grandFinal);
                }

                // loser advancement
                if (r == 1) {
                    // Two WR1 losers feed one LB1 node. Node p -> LB1 at (p+1)/2.
                    BracketNode lbTarget = lb.get(0).get((p - 1) / 2);
                    node.setLoserAdvancesToNode(lbTarget);
                } else if (r < k) {
                    // WR r (2 <= r < k): loser feeds LB round 2*(r-1), 1:1 with position.
                    int targetLbRound = 2 * (r - 1);
                    BracketNode lbTarget = lb.get(targetLbRound - 1).get(p - 1);
                    node.setLoserAdvancesToNode(lbTarget);
                } else {
                    // WB final: loser feeds the last LB round (LB final), single node.
                    int lbRounds = 2 * k - 2;
                    BracketNode lbTarget = lb.get(lbRounds - 1).get(0);
                    node.setLoserAdvancesToNode(lbTarget);
                }
            }
        }
    }

    private void wireLosersBracket(List<List<BracketNode>> lb, BracketNode grandFinal) {
        int lbRounds = lb.size();
        for (int r = 1; r <= lbRounds; r++) {
            List<BracketNode> round = lb.get(r - 1);
            for (int p = 1; p <= round.size(); p++) {
                BracketNode node = round.get(p - 1);
                if (r == lbRounds) {
                    node.setWinnerAdvancesToNode(grandFinal);
                } else {
                    int nextR = r + 1;
                    BracketNode next;
                    if (nextR % 2 == 1) {
                        // Consolidation: halve. Two round-r nodes feed one round-(r+1) node.
                        next = lb.get(nextR - 1).get((p - 1) / 2);
                    } else {
                        // Fold-in round: 1:1 with positions.
                        next = lb.get(nextR - 1).get(p - 1);
                    }
                    node.setWinnerAdvancesToNode(next);
                }
                // Losers of LB games are eliminated — no further advancement.
            }
        }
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
