package com.dtached.team.application.service;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamNeed;
import com.dtached.team.infrastructure.repository.TeamNeedRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.team.application.service.TeamNeedService;

@ExtendWith(MockitoExtension.class)
class TeamNeedServiceTest {

    @Mock private TeamNeedRepository teamNeedRepository;
    @Mock private TeamRepository teamRepository;
    @InjectMocks private TeamNeedService teamNeedService;

    // ─── getTeamNeeds() ───

    @Test
    void getTeamNeeds_shouldReturnNeeds() {
        TeamNeed need = TeamNeed.builder().id(1L).position("QB").count(1).build();
        when(teamNeedRepository.findByTeamId(1L)).thenReturn(List.of(need));

        List<TeamNeed> result = teamNeedService.getTeamNeeds(1L);

        assertEquals(1, result.size());
        assertEquals("QB", result.get(0).getPosition());
    }

    @Test
    void getTeamNeeds_shouldReturnEmptyForNoNeeds() {
        when(teamNeedRepository.findByTeamId(5L)).thenReturn(List.of());
        assertEquals(0, teamNeedService.getTeamNeeds(5L).size());
    }

    // ─── getAllNeeds() ───

    @Test
    void getAllNeeds_shouldReturnAll() {
        when(teamNeedRepository.findAll()).thenReturn(List.of(
                TeamNeed.builder().position("QB").build(),
                TeamNeed.builder().position("WR").build()
        ));
        assertEquals(2, teamNeedService.getAllNeeds().size());
    }

    // ─── addNeed() ───

    @Test
    void addNeed_shouldCreateNeedWithUppercasePosition() {
        Team team = Team.builder().id(1L).name("Team").build();
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
        when(teamNeedRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        TeamNeed result = teamNeedService.addNeed(1L, "quarterback", 2);

        assertEquals("QUARTERBACK", result.getPosition());
        assertEquals(2, result.getCount());
        assertEquals(team, result.getTeam());
    }

    @Test
    void addNeed_shouldThrowForNonExistentTeam() {
        when(teamRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> teamNeedService.addNeed(999L, "WR", 1));
    }

    // ─── removeNeed() ───

    @Test
    void removeNeed_shouldCallDelete() {
        teamNeedService.removeNeed(1L);
        verify(teamNeedRepository).deleteById(1L);
    }
}
