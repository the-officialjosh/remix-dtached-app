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
 * Unit tests for {@link ConsolationBracketGeneratorService}.
 *
 * <p>References issue #769 — Tournament v2 B.10.
 */
@ExtendWith(MockitoExtension.class)
class ConsolationBracketGeneratorServiceTest {

    @Mock private BracketRepository bracketRepository;
    @Mock private EventRepository eventRepository;
    @Mock private TeamRepository teamRepository;
    @InjectMocks private ConsolationBracketGeneratorService service;

    // ────────────────────── guards / validation ──────────────────────

    @Test
    void generate_rejectsNonPowerOfTwoPlacementCount() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 2L, 3L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("placement team count");

        verify(bracketRepository, never()).save(any());
    }

    @Test
    void generate_rejectsTooManyTeams() {
        List<Long> sixteen = new ArrayList<>();
        for (long i = 1; i <= 16; i++) sixteen.add(i);
        assertThatThrownBy(() -> service.generate(1L, sixteen))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("placement team count");
    }

    @Test
    void generate_rejectsEmptyList() {
        assertThatThrownBy(() -> service.generate(1L, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generate_rejectsDuplicateTeamIds() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 1L, 2L, 3L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicates");
    }

    @Test
    void generate_rejectsWhenConsolationBracketAlreadyExists() {
        Long eventId = 99L;
        List<Long> teamIds = List.of(1L, 2L, 3L, 4L);
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.CONSOLATION))
                .thenReturn(Optional.of(new Bracket()));

        assertThatThrownBy(() -> service.generate(eventId, teamIds))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already exists");

        verify(bracketRepository, never()).save(any());
    }

    // ───────────────────────── shape: 2 teams ─────────────────────────

    @Test
    void generate_2teams_buildsSingleThirdPlaceGame() {
        List<Long> ids = List.of(10L, 20L);
        Bracket saved = stubGenerate(1L, ids);

        assertThat(saved.getBracketType()).isEqualTo(BracketType.CONSOLATION);
        assertThat(saved.getNodes()).hasSize(1);

        BracketNode node = saved.getNodes().get(0);
        assertThat(node.getNodeNumber()).isEqualTo(1);
        assertThat(node.getRound()).isEqualTo(1);
        assertThat(node.getPositionInRound()).isEqualTo(1);
        assertThat(node.getHomeTeam().getId()).isEqualTo(10L);
        assertThat(node.getAwayTeam().getId()).isEqualTo(20L);
        assertThat(node.getSeedHome()).isEqualTo(1);
        assertThat(node.getSeedAway()).isEqualTo(2);

        // Single placement final — no advancement wiring.
        assertThat(node.getWinnerAdvancesToNode()).isNull();
        assertThat(node.getLoserAdvancesToNode()).isNull();
    }

    // ───────────────────────── shape: 4 teams ─────────────────────────

    @Test
    void generate_4teams_buildsTwoRoundLadder() {
        List<Long> ids = List.of(10L, 20L, 30L, 40L);
        Bracket saved = stubGenerate(1L, ids);

        // 4-team placement ladder: R1 = 2 nodes, R2 = 2 nodes → 4 total.
        assertThat(saved.getNodes()).hasSize(4);

        List<BracketNode> r1 = nodesInRound(saved, 1);
        List<BracketNode> r2 = nodesInRound(saved, 2);
        assertThat(r1).hasSize(2);
        assertThat(r2).hasSize(2);

        // Node numbers 1..4 unique.
        List<Integer> numbers = saved.getNodes().stream()
                .map(BracketNode::getNodeNumber).collect(Collectors.toList());
        assertThat(new HashSet<>(numbers)).hasSize(4);
        assertThat(numbers).containsExactlyInAnyOrder(1, 2, 3, 4);

        // R1 seeding: pos 1 → seeds 1v4, pos 2 → seeds 2v3.
        BracketNode r1p1 = findByPosition(r1, 1);
        BracketNode r1p2 = findByPosition(r1, 2);
        assertThat(r1p1.getSeedHome()).isEqualTo(1);
        assertThat(r1p1.getSeedAway()).isEqualTo(4);
        assertThat(r1p1.getHomeTeam().getId()).isEqualTo(10L);
        assertThat(r1p1.getAwayTeam().getId()).isEqualTo(40L);
        assertThat(r1p2.getSeedHome()).isEqualTo(2);
        assertThat(r1p2.getSeedAway()).isEqualTo(3);
        assertThat(r1p2.getHomeTeam().getId()).isEqualTo(20L);
        assertThat(r1p2.getAwayTeam().getId()).isEqualTo(30L);

        // R2 nodes have no team ids yet.
        for (BracketNode n : r2) {
            assertThat(n.getHomeTeam()).isNull();
            assertThat(n.getAwayTeam()).isNull();
            assertThat(n.getSeedHome()).isNull();
            assertThat(n.getSeedAway()).isNull();
        }

        // Both R1 nodes send winner → R2-1 (3rd-place game), loser → R2-2 (5th-place game).
        BracketNode winnerGame = findByPosition(r2, 1);
        BracketNode loserGame = findByPosition(r2, 2);
        assertThat(r1p1.getWinnerAdvancesToNode()).isEqualTo(winnerGame);
        assertThat(r1p2.getWinnerAdvancesToNode()).isEqualTo(winnerGame);
        assertThat(r1p1.getLoserAdvancesToNode()).isEqualTo(loserGame);
        assertThat(r1p2.getLoserAdvancesToNode()).isEqualTo(loserGame);

        // R2 placement finals — NEITHER winner nor loser advancement.
        for (BracketNode n : r2) {
            assertThat(n.getWinnerAdvancesToNode()).isNull();
            assertThat(n.getLoserAdvancesToNode()).isNull();
        }
    }

    // ───────────────────────── shape: 8 teams ─────────────────────────

    @Test
    void generate_8teams_buildsThreeRoundLadder() {
        List<Long> ids = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        Bracket saved = stubGenerate(42L, ids);

        // 8-team placement ladder: R1 = 4, R2 = 4, R3 = 4 → 12 total.
        assertThat(saved.getNodes()).hasSize(12);

        List<BracketNode> r1 = nodesInRound(saved, 1);
        List<BracketNode> r2 = nodesInRound(saved, 2);
        List<BracketNode> r3 = nodesInRound(saved, 3);
        assertThat(r1).hasSize(4);
        assertThat(r2).hasSize(4);
        assertThat(r3).hasSize(4);

        // Node numbers 1..12 unique.
        Set<Integer> numbers = saved.getNodes().stream()
                .map(BracketNode::getNodeNumber).collect(Collectors.toSet());
        assertThat(numbers).hasSize(12);

        // R1 seeding: 1v8, 2v7, 3v6, 4v5.
        assertThat(findByPosition(r1, 1).getSeedHome()).isEqualTo(1);
        assertThat(findByPosition(r1, 1).getSeedAway()).isEqualTo(8);
        assertThat(findByPosition(r1, 2).getSeedHome()).isEqualTo(2);
        assertThat(findByPosition(r1, 2).getSeedAway()).isEqualTo(7);
        assertThat(findByPosition(r1, 3).getSeedHome()).isEqualTo(3);
        assertThat(findByPosition(r1, 3).getSeedAway()).isEqualTo(6);
        assertThat(findByPosition(r1, 4).getSeedHome()).isEqualTo(4);
        assertThat(findByPosition(r1, 4).getSeedAway()).isEqualTo(5);

        // Later rounds have no team ids.
        for (BracketNode n : r2) assertThat(n.getHomeTeam()).isNull();
        for (BracketNode n : r3) assertThat(n.getHomeTeam()).isNull();

        // R1 → R2 wiring: step=1.
        //   Pair (R1-1, R1-2): winner → R2-1, loser → R2-2.
        //   Pair (R1-3, R1-4): winner → R2-3, loser → R2-4.
        assertThat(findByPosition(r1, 1).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r2, 1));
        assertThat(findByPosition(r1, 2).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r2, 1));
        assertThat(findByPosition(r1, 1).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r2, 2));
        assertThat(findByPosition(r1, 2).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r2, 2));
        assertThat(findByPosition(r1, 3).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r2, 3));
        assertThat(findByPosition(r1, 4).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r2, 3));
        assertThat(findByPosition(r1, 3).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r2, 4));
        assertThat(findByPosition(r1, 4).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r2, 4));

        // R2 → R3 wiring: step=2.
        //   Pair (R2-1, R2-3) — both winners-side: winner → R3-1 (3rd), loser → R3-3 (5th).
        //   Pair (R2-2, R2-4) — both losers-side:  winner → R3-2 (7th), loser → R3-4 (9th).
        assertThat(findByPosition(r2, 1).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r3, 1));
        assertThat(findByPosition(r2, 3).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r3, 1));
        assertThat(findByPosition(r2, 1).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r3, 3));
        assertThat(findByPosition(r2, 3).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r3, 3));
        assertThat(findByPosition(r2, 2).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r3, 2));
        assertThat(findByPosition(r2, 4).getWinnerAdvancesToNode())
                .isEqualTo(findByPosition(r3, 2));
        assertThat(findByPosition(r2, 2).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r3, 4));
        assertThat(findByPosition(r2, 4).getLoserAdvancesToNode())
                .isEqualTo(findByPosition(r3, 4));

        // Every R1 and R2 node has BOTH winner and loser advancement wired.
        for (BracketNode n : r1) {
            assertThat(n.getWinnerAdvancesToNode()).isNotNull();
            assertThat(n.getLoserAdvancesToNode()).isNotNull();
        }
        for (BracketNode n : r2) {
            assertThat(n.getWinnerAdvancesToNode()).isNotNull();
            assertThat(n.getLoserAdvancesToNode()).isNotNull();
        }

        // R3 placement finals — NEITHER winner nor loser advancement.
        for (BracketNode n : r3) {
            assertThat(n.getWinnerAdvancesToNode()).isNull();
            assertThat(n.getLoserAdvancesToNode()).isNull();
        }
    }

    // ──────────────────────────── helpers ────────────────────────────

    private Bracket stubGenerate(Long eventId, List<Long> teamIds) {
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.CONSOLATION))
                .thenReturn(Optional.empty());

        List<Team> teams = new ArrayList<>();
        for (Long id : teamIds) {
            Team t = Team.builder().name("Team " + id).build();
            t.setId(id);
            teams.add(t);
        }
        when(teamRepository.findAllById(teamIds)).thenReturn(teams);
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
