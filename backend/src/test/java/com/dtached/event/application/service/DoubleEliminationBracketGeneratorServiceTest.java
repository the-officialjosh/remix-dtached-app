package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.repository.BracketRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DoubleEliminationBracketGeneratorService}.
 *
 * <p>References issue #765 — Tournament v2 B.9.
 */
@ExtendWith(MockitoExtension.class)
class DoubleEliminationBracketGeneratorServiceTest {

    @Mock private BracketRepository bracketRepository;
    @Mock private EventRepository eventRepository;
    @Mock private TeamRepository teamRepository;
    @InjectMocks private DoubleEliminationBracketGeneratorService service;

    // ────────────────────── guards / validation ──────────────────────

    @Test
    void generate_rejectsNonPowerOfTwoTeamCount() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 2L, 3L, 4L, 5L, 6L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("team count");

        verify(bracketRepository, never()).save(any());
    }

    @Test
    void generate_rejectsFewerThanFourTeams() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 2L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generate_rejectsDuplicateTeamIds() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 1L, 2L, 3L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicates");
    }

    @Test
    void generate_rejectsWhenDoubleElimBracketAlreadyExists() {
        Long eventId = 99L;
        List<Long> teamIds = List.of(1L, 2L, 3L, 4L);
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.DOUBLE_ELIM))
                .thenReturn(Optional.of(new Bracket()));

        assertThatThrownBy(() -> service.generate(eventId, teamIds))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already exists");

        verify(bracketRepository, never()).save(any());
    }

    // ───────────────────────── shape: 4 teams ─────────────────────────

    @Test
    void generate_4teams_buildsCorrectShape() {
        List<Long> ids = List.of(10L, 20L, 30L, 40L);
        Bracket saved = stubGenerate(1L, ids);

        // 4-team DE: WB=2+1=3, LB=1+1=2, GF=1 → 6 nodes
        assertThat(saved.getNodes()).hasSize(6);

        // Node numbers: 1..6, unique
        List<Integer> numbers = saved.getNodes().stream()
                .map(BracketNode::getNodeNumber).collect(Collectors.toList());
        assertThat(new HashSet<>(numbers)).hasSize(6);
        assertThat(numbers).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6);

        // WR1 (round=1) has 2 nodes; each seeded with teams.
        List<BracketNode> wr1 = nodesInRound(saved, 1);
        assertThat(wr1).hasSize(2);
        // Pairing: (seed 1, seed 4), (seed 2, seed 3)
        BracketNode pos1 = findByPosition(wr1, 1);
        BracketNode pos2 = findByPosition(wr1, 2);
        assertThat(pos1.getSeedHome()).isEqualTo(1);
        assertThat(pos1.getSeedAway()).isEqualTo(4);
        assertThat(pos1.getHomeTeam().getId()).isEqualTo(10L);
        assertThat(pos1.getAwayTeam().getId()).isEqualTo(40L);
        assertThat(pos2.getSeedHome()).isEqualTo(2);
        assertThat(pos2.getSeedAway()).isEqualTo(3);

        // WR2 (WB final) has 1 node; no team ids yet.
        List<BracketNode> wr2 = nodesInRound(saved, 2);
        assertThat(wr2).hasSize(1);
        assertThat(wr2.get(0).getHomeTeam()).isNull();
        assertThat(wr2.get(0).getAwayTeam()).isNull();

        // LB rounds present: 2 rounds of 1 node each (rounds 3 and 4 since WB took 1..2).
        List<BracketNode> lb1 = nodesInRound(saved, 3);
        List<BracketNode> lb2 = nodesInRound(saved, 4);
        assertThat(lb1).hasSize(1);
        assertThat(lb2).hasSize(1);

        // WR1 nodes: winner → WR2, loser → LB1.
        assertThat(pos1.getWinnerAdvancesToNode()).isEqualTo(wr2.get(0));
        assertThat(pos2.getWinnerAdvancesToNode()).isEqualTo(wr2.get(0));
        assertThat(pos1.getLoserAdvancesToNode()).isEqualTo(lb1.get(0));
        assertThat(pos2.getLoserAdvancesToNode()).isEqualTo(lb1.get(0));

        // WB final: winner → GF, loser → LB final (LB2).
        BracketNode gf = saved.getNodes().stream()
                .filter(n -> n.getWinnerAdvancesToNode() == null)
                .findFirst().orElseThrow();
        assertThat(wr2.get(0).getWinnerAdvancesToNode()).isEqualTo(gf);
        assertThat(wr2.get(0).getLoserAdvancesToNode()).isEqualTo(lb2.get(0));

        // LB1 winner → LB2; LB2 winner → GF.
        assertThat(lb1.get(0).getWinnerAdvancesToNode()).isEqualTo(lb2.get(0));
        assertThat(lb2.get(0).getWinnerAdvancesToNode()).isEqualTo(gf);

        // Every non-terminal node has a winnerAdvancesToNode.
        long terminals = saved.getNodes().stream()
                .filter(n -> n.getWinnerAdvancesToNode() == null).count();
        assertThat(terminals).isEqualTo(1); // only the grand final

        // Every WB node except the GF has loserAdvancesToNode.
        assertThat(pos1.getLoserAdvancesToNode()).isNotNull();
        assertThat(pos2.getLoserAdvancesToNode()).isNotNull();
        assertThat(wr2.get(0).getLoserAdvancesToNode()).isNotNull();
    }

    // ───────────────────────── shape: 8 teams ─────────────────────────

    @Test
    void generate_8teams_buildsCorrectShape() {
        List<Long> ids = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        Bracket saved = stubGenerate(42L, ids);

        // 8-team DE: WB=4+2+1=7, LB=2+2+1+1=6, GF=1 → 14 nodes.
        assertThat(saved.getNodes()).hasSize(14);

        // WB rounds
        assertThat(nodesInRound(saved, 1)).hasSize(4);
        assertThat(nodesInRound(saved, 2)).hasSize(2);
        assertThat(nodesInRound(saved, 3)).hasSize(1);

        // LB rounds (round numbers 4..7 since k=3)
        assertThat(nodesInRound(saved, 4)).hasSize(2); // LB1
        assertThat(nodesInRound(saved, 5)).hasSize(2); // LB2
        assertThat(nodesInRound(saved, 6)).hasSize(1); // LB3
        assertThat(nodesInRound(saved, 7)).hasSize(1); // LB4 (LB final)

        // Node numbers unique, 1..14
        Set<Integer> numbers = saved.getNodes().stream()
                .map(BracketNode::getNodeNumber).collect(Collectors.toSet());
        assertThat(numbers).hasSize(14);

        // WR1: seed pairing 1-8, 2-7, 3-6, 4-5
        List<BracketNode> wr1 = nodesInRound(saved, 1);
        assertThat(findByPosition(wr1, 1).getSeedHome()).isEqualTo(1);
        assertThat(findByPosition(wr1, 1).getSeedAway()).isEqualTo(8);
        assertThat(findByPosition(wr1, 4).getSeedHome()).isEqualTo(4);
        assertThat(findByPosition(wr1, 4).getSeedAway()).isEqualTo(5);

        // WR1 losers: positions 1,2 → LB1 position 1; positions 3,4 → LB1 position 2
        List<BracketNode> lb1 = nodesInRound(saved, 4);
        assertThat(findByPosition(wr1, 1).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(lb1, 1));
        assertThat(findByPosition(wr1, 2).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(lb1, 1));
        assertThat(findByPosition(wr1, 3).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(lb1, 2));
        assertThat(findByPosition(wr1, 4).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(lb1, 2));

        // WR2 losers → LB2 (1:1)
        List<BracketNode> wr2 = nodesInRound(saved, 2);
        List<BracketNode> lb2 = nodesInRound(saved, 5);
        assertThat(findByPosition(wr2, 1).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(lb2, 1));
        assertThat(findByPosition(wr2, 2).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(lb2, 2));

        // WB final loser → LB final (LB4)
        BracketNode wbFinal = nodesInRound(saved, 3).get(0);
        BracketNode lbFinal = nodesInRound(saved, 7).get(0);
        assertThat(wbFinal.getLoserAdvancesToNode()).isEqualTo(lbFinal);

        // LB wiring: LB1 → LB2 (fold, 1:1)
        assertThat(findByPosition(lb1, 1).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(lb2, 1));
        assertThat(findByPosition(lb1, 2).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(lb2, 2));

        // LB2 → LB3 (consolidation, halve)
        List<BracketNode> lb3 = nodesInRound(saved, 6);
        assertThat(findByPosition(lb2, 1).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(lb3, 1));
        assertThat(findByPosition(lb2, 2).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(lb3, 1));

        // LB3 → LB4 (fold, 1:1)
        assertThat(findByPosition(lb3, 1).getWinnerAdvancesToNode()).isEqualTo(lbFinal);

        // GF is the single terminal node.
        long terminalCount = saved.getNodes().stream()
                .filter(n -> n.getWinnerAdvancesToNode() == null).count();
        assertThat(terminalCount).isEqualTo(1);

        // WB final winner + LB final winner both feed the GF.
        BracketNode gf = saved.getNodes().stream()
                .filter(n -> n.getWinnerAdvancesToNode() == null).findFirst().orElseThrow();
        assertThat(wbFinal.getWinnerAdvancesToNode()).isEqualTo(gf);
        assertThat(lbFinal.getWinnerAdvancesToNode()).isEqualTo(gf);

        // Only WB nodes have loserAdvancesToNode populated; LB nodes' losers are eliminated.
        long lbWithLoserAdvance = Arrays.asList(4, 5, 6, 7).stream()
                .flatMap(r -> nodesInRound(saved, r).stream())
                .filter(n -> n.getLoserAdvancesToNode() != null).count();
        assertThat(lbWithLoserAdvance).isZero();
    }

    // ──────────────────────────── helpers ────────────────────────────

    private Bracket stubGenerate(Long eventId, List<Long> teamIds) {
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.DOUBLE_ELIM))
                .thenReturn(Optional.empty());

        List<Team> teams = new ArrayList<>();
        for (Long id : teamIds) {
            Team t = Team.builder().name("Team " + id).build();
            t.setId(id);
            teams.add(t);
        }
        when(teamRepository.findAllById(teamIds)).thenReturn(teams);
        // Save returns the same bracket — we inspect in-memory shape.
        when(bracketRepository.save(any(Bracket.class))).thenAnswer(inv -> inv.getArgument(0));

        return service.generate(eventId, teamIds);
    }

    private List<BracketNode> nodesInRound(Bracket bracket, int round) {
        return bracket.getNodes().stream()
                .filter(n -> n.getRound() == round)
                .sorted((a, b) -> Integer.compare(a.getPositionInRound(), b.getPositionInRound()))
                .collect(Collectors.toList());
    }

    private BracketNode findByPosition(List<BracketNode> nodes, int position) {
        return nodes.stream()
                .filter(n -> n.getPositionInRound() == position)
                .findFirst().orElseThrow();
    }
}
