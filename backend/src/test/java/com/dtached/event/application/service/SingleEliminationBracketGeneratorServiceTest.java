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
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SingleEliminationBracketGeneratorService}.
 *
 * <p>Issue #760 — Tournament v2 B.8.
 */
@ExtendWith(MockitoExtension.class)
class SingleEliminationBracketGeneratorServiceTest {

    @Mock private BracketRepository bracketRepository;
    @Mock private EventRepository eventRepository;
    @Mock private TeamRepository teamRepository;
    @InjectMocks private SingleEliminationBracketGeneratorService service;

    // ────────────────────── guards / validation ──────────────────────

    @Test
    void generate_rejectsNonPowerOfTwoTeamCount() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 2L, 3L, 4L, 5L, 6L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("team count");
        verify(bracketRepository, never()).save(any());
    }

    @Test
    void generate_rejectsTooManyTeams() {
        List<Long> tooMany = new ArrayList<>();
        for (long i = 1; i <= 32; i++) tooMany.add(i);
        assertThatThrownBy(() -> service.generate(1L, tooMany))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generate_rejectsDuplicateTeamIds() {
        assertThatThrownBy(() -> service.generate(1L, List.of(1L, 1L, 2L, 3L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicates");
    }

    @Test
    void generate_rejectsEmptyList() {
        assertThatThrownBy(() -> service.generate(1L, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generate_rejectsWhenSingleElimBracketAlreadyExists() {
        Long eventId = 99L;
        List<Long> teamIds = List.of(1L, 2L, 3L, 4L);
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.SINGLE_ELIM))
                .thenReturn(Optional.of(new Bracket()));

        assertThatThrownBy(() -> service.generate(eventId, teamIds))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void generate_rejectsMissingTeam() {
        Long eventId = 1L;
        List<Long> teamIds = List.of(1L, 2L, 3L, 4L);
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.SINGLE_ELIM))
                .thenReturn(Optional.empty());
        when(teamRepository.findAllById(teamIds)).thenReturn(List.of(team(1L), team(2L), team(3L))); // missing 4L

        assertThatThrownBy(() -> service.generate(eventId, teamIds))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Teams not found");
    }

    // ────────────────────── shape tests ──────────────────────

    @Test
    void generate_fourTeams_producesThreeNodesAcrossTwoRounds() {
        Bracket saved = runGenerate(1L, List.of(100L, 200L, 300L, 400L));

        // 4 teams, k=2 → round 1 has 2 nodes, round 2 has 1 node. Total 3.
        assertThat(saved.getNodes()).hasSize(3);

        List<BracketNode> r1 = nodesInRound(saved, 1);
        List<BracketNode> r2 = nodesInRound(saved, 2);
        assertThat(r1).hasSize(2);
        assertThat(r2).hasSize(1);

        // Seeding: node 1 = seed 1 vs 4; node 2 = seed 2 vs 3.
        BracketNode n1 = r1.get(0);
        BracketNode n2 = r1.get(1);
        assertThat(n1.getSeedHome()).isEqualTo(1);
        assertThat(n1.getSeedAway()).isEqualTo(4);
        assertThat(n1.getHomeTeam().getId()).isEqualTo(100L);
        assertThat(n1.getAwayTeam().getId()).isEqualTo(400L);
        assertThat(n2.getSeedHome()).isEqualTo(2);
        assertThat(n2.getSeedAway()).isEqualTo(3);
        assertThat(n2.getHomeTeam().getId()).isEqualTo(200L);
        assertThat(n2.getAwayTeam().getId()).isEqualTo(300L);

        // Both round-1 winners advance to the single round-2 node.
        assertThat(n1.getWinnerAdvancesToNode()).isEqualTo(r2.get(0));
        assertThat(n2.getWinnerAdvancesToNode()).isEqualTo(r2.get(0));
        // Final has no advancement.
        assertThat(r2.get(0).getWinnerAdvancesToNode()).isNull();
    }

    @Test
    void generate_eightTeams_producesSevenNodesAcrossThreeRounds() {
        List<Long> ids = List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        Bracket saved = runGenerate(2L, ids);

        assertThat(saved.getNodes()).hasSize(7);
        assertThat(nodesInRound(saved, 1)).hasSize(4);
        assertThat(nodesInRound(saved, 2)).hasSize(2);
        assertThat(nodesInRound(saved, 3)).hasSize(1);

        // Each round-1 node correctly seeded: 1-8, 2-7, 3-6, 4-5.
        List<BracketNode> r1 = nodesInRound(saved, 1);
        assertThat(r1.get(0).getSeedHome()).isEqualTo(1);
        assertThat(r1.get(0).getSeedAway()).isEqualTo(8);
        assertThat(r1.get(3).getSeedHome()).isEqualTo(4);
        assertThat(r1.get(3).getSeedAway()).isEqualTo(5);
    }

    @Test
    void generate_sixteenTeams_producesFifteenNodesAcrossFourRounds() {
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= 16; i++) ids.add(i * 10);
        Bracket saved = runGenerate(3L, ids);

        assertThat(saved.getNodes()).hasSize(15);
        assertThat(nodesInRound(saved, 1)).hasSize(8);
        assertThat(nodesInRound(saved, 2)).hasSize(4);
        assertThat(nodesInRound(saved, 3)).hasSize(2);
        assertThat(nodesInRound(saved, 4)).hasSize(1);
    }

    @Test
    void generate_twoTeams_oneFinalNode() {
        Bracket saved = runGenerate(4L, List.of(1L, 2L));

        assertThat(saved.getNodes()).hasSize(1);
        BracketNode finalNode = saved.getNodes().get(0);
        assertThat(finalNode.getSeedHome()).isEqualTo(1);
        assertThat(finalNode.getSeedAway()).isEqualTo(2);
        assertThat(finalNode.getWinnerAdvancesToNode()).isNull();
    }

    @Test
    void generate_losersAreEliminated_noLoserAdvancement() {
        Bracket saved = runGenerate(5L, List.of(1L, 2L, 3L, 4L));
        assertThat(saved.getNodes())
                .allSatisfy(n -> assertThat(n.getLoserAdvancesToNode()).isNull());
    }

    // ──────────────────────────── helpers ────────────────────────────

    private Bracket runGenerate(Long eventId, List<Long> teamIds) {
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(eventId);
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(event));
        when(bracketRepository.findByEventIdAndBracketType(eventId, BracketType.SINGLE_ELIM))
                .thenReturn(Optional.empty());
        List<Team> teams = teamIds.stream().map(this::team).collect(Collectors.toList());
        when(teamRepository.findAllById(teamIds)).thenReturn(teams);
        when(bracketRepository.save(any(Bracket.class))).thenAnswer(inv -> inv.getArgument(0));

        return service.generate(eventId, teamIds);
    }

    private Team team(Long id) {
        Team t = new Team();
        t.setId(id);
        return t;
    }

    private List<BracketNode> nodesInRound(Bracket bracket, int round) {
        return bracket.getNodes().stream()
                .filter(n -> n.getRound() == round)
                .sorted((a, b) -> Integer.compare(a.getPositionInRound(), b.getPositionInRound()))
                .collect(Collectors.toList());
    }
}
