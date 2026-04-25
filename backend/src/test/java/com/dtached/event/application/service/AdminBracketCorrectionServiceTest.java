package com.dtached.event.application.service;

import com.dtached.event.domain.entity.BracketCorrection;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.event.infrastructure.repository.BracketCorrectionRepository;
import com.dtached.event.infrastructure.repository.BracketNodeRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AdminBracketCorrectionService}.
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
@ExtendWith(MockitoExtension.class)
class AdminBracketCorrectionServiceTest {

    @Mock private BracketNodeRepository       bracketNodeRepository;
    @Mock private BracketCorrectionRepository correctionRepository;
    @Mock private TeamRepository              teamRepository;

    @InjectMocks
    private AdminBracketCorrectionService service;

    @Test
    void correctWinner_flipsWinnerAndPersistsAudit() {
        Team home = team(10L);
        Team away = team(20L);
        BracketNode node = new BracketNode();
        node.setId(5L);
        node.setHomeTeam(home);
        node.setAwayTeam(away);
        node.setWinnerTeam(home);

        when(bracketNodeRepository.findById(5L)).thenReturn(Optional.of(node));
        when(teamRepository.findById(20L)).thenReturn(Optional.of(away));
        when(correctionRepository.save(any(BracketCorrection.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        BracketCorrection saved = service.correctWinner(5L, 20L, 99L, "scoring error");

        assertThat(node.getWinnerTeam()).isEqualTo(away);
        verify(bracketNodeRepository).save(node);

        ArgumentCaptor<BracketCorrection> captor = ArgumentCaptor.forClass(BracketCorrection.class);
        verify(correctionRepository).save(captor.capture());
        BracketCorrection persisted = captor.getValue();
        assertThat(persisted.getBracketNode()).isEqualTo(node);
        assertThat(persisted.getOldWinnerTeam()).isEqualTo(home);
        assertThat(persisted.getNewWinnerTeam()).isEqualTo(away);
        assertThat(persisted.getAdminUserId()).isEqualTo(99L);
        assertThat(persisted.getReason()).isEqualTo("scoring error");

        assertThat(saved).isSameAs(persisted);
    }

    @Test
    void correctWinner_nullOldWinnerIsAllowed() {
        Team home = team(10L);
        Team away = team(20L);
        BracketNode node = new BracketNode();
        node.setId(5L);
        node.setHomeTeam(home);
        node.setAwayTeam(away);
        node.setWinnerTeam(null);

        when(bracketNodeRepository.findById(5L)).thenReturn(Optional.of(node));
        when(teamRepository.findById(10L)).thenReturn(Optional.of(home));
        when(correctionRepository.save(any(BracketCorrection.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        service.correctWinner(5L, 10L, null, null);

        ArgumentCaptor<BracketCorrection> captor = ArgumentCaptor.forClass(BracketCorrection.class);
        verify(correctionRepository).save(captor.capture());
        assertThat(captor.getValue().getOldWinnerTeam()).isNull();
        assertThat(captor.getValue().getNewWinnerTeam()).isEqualTo(home);
    }

    @Test
    void correctWinner_rejectsNonParticipantTeam() {
        Team home = team(10L);
        Team away = team(20L);
        Team stranger = team(99L);
        BracketNode node = new BracketNode();
        node.setId(5L);
        node.setHomeTeam(home);
        node.setAwayTeam(away);

        when(bracketNodeRepository.findById(5L)).thenReturn(Optional.of(node));
        when(teamRepository.findById(99L)).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> service.correctWinner(5L, 99L, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not a participant");

        verify(bracketNodeRepository, never()).save(any());
        verify(correctionRepository, never()).save(any());
    }

    @Test
    void correctWinner_missingNode_throws() {
        when(bracketNodeRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.correctWinner(404L, 10L, null, null))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("BracketNode");
    }

    @Test
    void correctWinner_missingTeam_throws() {
        BracketNode node = new BracketNode();
        node.setId(5L);
        when(bracketNodeRepository.findById(5L)).thenReturn(Optional.of(node));
        when(teamRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.correctWinner(5L, 77L, null, null))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Team");
    }

    private static Team team(Long id) {
        Team t = new Team();
        t.setId(id);
        return t;
    }
}
