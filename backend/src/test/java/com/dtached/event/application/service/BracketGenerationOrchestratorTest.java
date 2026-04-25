package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link BracketGenerationOrchestrator}.
 *
 * <p>Issue #774 — Tournament v2 B.11.
 */
@ExtendWith(MockitoExtension.class)
class BracketGenerationOrchestratorTest {

    @Mock private StandingsService                          standingsService;
    @Mock private StandingsEntryRepository                  standingsEntryRepository;
    @Mock private SingleEliminationBracketGeneratorService  singleElim;
    @Mock private DoubleEliminationBracketGeneratorService  doubleElim;
    @Mock private ConsolationBracketGeneratorService        consolation;

    @InjectMocks
    private BracketGenerationOrchestrator orchestrator;

    @Test
    void recomputeStandingsAndSeeds_callsPipelineInOrder() {
        StandingsEntry row = new StandingsEntry();
        when(standingsEntryRepository.findByEventId(7L)).thenReturn(List.of(row));

        List<StandingsEntry> out = orchestrator.recomputeStandingsAndSeeds(7L);

        var order = inOrder(standingsService, standingsEntryRepository);
        order.verify(standingsService).recomputeForEvent(7L);
        order.verify(standingsService).computeSeeds(7L);
        order.verify(standingsEntryRepository).findByEventId(7L);

        assertThat(out).containsExactly(row);
    }

    @Test
    void generateBracket_singleElim_dispatchesAndDerivesSeedsFromStandings() {
        when(standingsEntryRepository.findByEventId(7L)).thenReturn(List.of(
                entry(30L, 3),
                entry(10L, 1),
                entry(20L, 2)));
        Bracket bracket = new Bracket();
        when(singleElim.generate(eq(7L), anyList())).thenReturn(bracket);

        Bracket out = orchestrator.generateBracket(7L, BracketType.SINGLE_ELIM, null);

        ArgumentCaptor<List<Long>> cap = ArgumentCaptor.forClass(List.class);
        verify(singleElim).generate(eq(7L), cap.capture());
        assertThat(cap.getValue()).containsExactly(10L, 20L, 30L);
        assertThat(out).isSameAs(bracket);
        verifyNoInteractions(doubleElim, consolation);
    }

    @Test
    void generateBracket_doubleElim_usesExplicitSeedsWhenProvided() {
        Bracket bracket = new Bracket();
        when(doubleElim.generate(eq(7L), eq(List.of(4L, 3L, 2L, 1L)))).thenReturn(bracket);

        Bracket out = orchestrator.generateBracket(7L, BracketType.DOUBLE_ELIM, List.of(4L, 3L, 2L, 1L));

        assertThat(out).isSameAs(bracket);
        verifyNoInteractions(standingsEntryRepository, singleElim, consolation);
    }

    @Test
    void generateBracket_consolation_dispatches() {
        Bracket bracket = new Bracket();
        when(consolation.generate(eq(7L), eq(List.of(1L, 2L)))).thenReturn(bracket);

        orchestrator.generateBracket(7L, BracketType.CONSOLATION, List.of(1L, 2L));

        verify(consolation).generate(7L, List.of(1L, 2L));
        verifyNoInteractions(singleElim, doubleElim);
    }

    @Test
    void generateBracket_nullType_throws() {
        assertThatThrownBy(() -> orchestrator.generateBracket(7L, null, List.of(1L, 2L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generateBracket_noStandings_throwsWhenDerivingSeeds() {
        when(standingsEntryRepository.findByEventId(7L)).thenReturn(List.of());
        assertThatThrownBy(() -> orchestrator.generateBracket(7L, BracketType.SINGLE_ELIM, null))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void generateBracket_skipsStandingsRowsMissingSeedOrTeam() {
        StandingsEntry noSeed = entry(50L, null);
        StandingsEntry noTeam = new StandingsEntry();
        noTeam.setSeed(1);
        when(standingsEntryRepository.findByEventId(7L)).thenReturn(List.of(
                noSeed, noTeam, entry(10L, 2)));
        when(singleElim.generate(eq(7L), anyList())).thenReturn(new Bracket());

        orchestrator.generateBracket(7L, BracketType.SINGLE_ELIM, null);

        ArgumentCaptor<List<Long>> cap = ArgumentCaptor.forClass(List.class);
        verify(singleElim).generate(eq(7L), cap.capture());
        assertThat(cap.getValue()).containsExactly(10L);
    }

    private static StandingsEntry entry(Long teamId, Integer seed) {
        StandingsEntry e = new StandingsEntry();
        Team t = new Team();
        t.setId(teamId);
        e.setTeam(t);
        e.setSeed(seed);
        return e;
    }
}
