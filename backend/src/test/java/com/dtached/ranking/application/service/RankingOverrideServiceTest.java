package com.dtached.ranking.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.ranking.api.request.RankingOverrideRequest;
import com.dtached.ranking.api.response.RankingOverrideDTO;
import com.dtached.ranking.domain.entity.RankingOverride;
import com.dtached.ranking.domain.enums.RankingScopeType;
import com.dtached.ranking.domain.enums.RankingSubjectType;
import com.dtached.ranking.infrastructure.repository.RankingOverrideRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RankingOverrideServiceTest {

    @Mock private RankingOverrideRepository rankingOverrideRepository;
    @Mock private AuditService auditService;

    @InjectMocks private RankingOverrideService service;

    private RankingOverrideRequest request;

    @BeforeEach
    void setUp() {
        request = new RankingOverrideRequest();
        request.setScopeType(RankingScopeType.EVENT);
        request.setScopeRef("42");
        request.setSeason(null);
        request.setSubjectType(RankingSubjectType.TEAM);
        request.setSubjectId(7L);
        request.setOverrideRank(1);
        request.setReason("Finals tiebreaker decision");
    }

    @Test
    void createOrReplace_firstTime_savesAndAuditsCreate() {
        when(rankingOverrideRepository.findActiveForSubject(any(), any(), any(), any(), any()))
                .thenReturn(Optional.empty());
        when(rankingOverrideRepository.save(any())).thenAnswer(inv -> {
            RankingOverride o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });

        RankingOverrideDTO dto = service.createOrReplace(request, 99L);

        assertThat(dto.getOverrideRank()).isEqualTo(1);
        assertThat(dto.getSubjectId()).isEqualTo(7L);
        verify(auditService, times(1)).logAction(
                eq("RANKING_OVERRIDE"), anyLong(), eq("CREATE"), eq(99L), any(), anyString());
    }

    @Test
    void createOrReplace_whenExisting_softDeletesPriorAndLogsReplaceThenCreate() {
        RankingOverride prior = RankingOverride.builder()
                .scopeType(RankingScopeType.EVENT)
                .scopeRef("42")
                .subjectType(RankingSubjectType.TEAM)
                .subjectId(7L)
                .overrideRank(3)
                .reason("old")
                .createdBy(99L)
                .build();
        prior.setId(55L);
        when(rankingOverrideRepository.findActiveForSubject(any(), any(), any(), any(), any()))
                .thenReturn(Optional.of(prior));
        when(rankingOverrideRepository.save(any())).thenAnswer(inv -> {
            RankingOverride o = inv.getArgument(0);
            if (o.getId() == null) o.setId(101L);
            return o;
        });

        service.createOrReplace(request, 99L);

        ArgumentCaptor<RankingOverride> captor = ArgumentCaptor.forClass(RankingOverride.class);
        verify(rankingOverrideRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getDeletedAt()).isNotNull();
        verify(auditService).logAction(
                eq("RANKING_OVERRIDE"), eq(55L), eq("REPLACE"), eq(99L), any(), anyString());
        verify(auditService).logAction(
                eq("RANKING_OVERRIDE"), eq(101L), eq("CREATE"), eq(99L), any(), anyString());
    }

    @Test
    void softDelete_setsDeletedAtAndAudits() {
        RankingOverride o = RankingOverride.builder()
                .scopeType(RankingScopeType.EVENT)
                .scopeRef("42")
                .subjectType(RankingSubjectType.TEAM)
                .subjectId(7L)
                .overrideRank(1)
                .reason("r")
                .createdBy(99L)
                .build();
        o.setId(77L);
        when(rankingOverrideRepository.findById(77L)).thenReturn(Optional.of(o));
        when(rankingOverrideRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        boolean removed = service.softDelete(77L, 99L);

        assertThat(removed).isTrue();
        assertThat(o.getDeletedAt()).isNotNull();
        verify(auditService).logAction(
                eq("RANKING_OVERRIDE"), eq(77L), eq("DELETE"), eq(99L), any(), anyString());
    }

    @Test
    void softDelete_alreadyDeleted_returnsFalse() {
        RankingOverride o = RankingOverride.builder().build();
        o.setId(77L);
        o.setDeletedAt(LocalDateTime.now());
        when(rankingOverrideRepository.findById(77L)).thenReturn(Optional.of(o));

        boolean removed = service.softDelete(77L, 99L);

        assertThat(removed).isFalse();
    }

    @Test
    void overrideMap_keysBySubjectTypeAndId() {
        RankingOverride teamO = RankingOverride.builder()
                .scopeType(RankingScopeType.EVENT)
                .scopeRef("42")
                .subjectType(RankingSubjectType.TEAM)
                .subjectId(7L)
                .overrideRank(1)
                .build();
        RankingOverride playerO = RankingOverride.builder()
                .scopeType(RankingScopeType.EVENT)
                .scopeRef("42")
                .subjectType(RankingSubjectType.PLAYER)
                .subjectId(9L)
                .overrideRank(2)
                .build();
        when(rankingOverrideRepository.findActiveInScope(
                RankingScopeType.EVENT, "42", null))
                .thenReturn(List.of(teamO, playerO));

        var teamMap = service.overrideMap(
                RankingScopeType.EVENT, "42", null, RankingSubjectType.TEAM);

        assertThat(teamMap).containsOnly(java.util.Map.entry("TEAM:7", 1));
    }
}
