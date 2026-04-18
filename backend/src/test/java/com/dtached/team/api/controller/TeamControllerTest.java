package com.dtached.team.api.controller;

import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.application.service.TeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class TeamControllerTest {

    private MockMvc mockMvc;

    @Mock private TeamService teamService;
    @InjectMocks private TeamController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getTeams_shouldReturnTeamsByType() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Lions").build();
        when(teamService.getTeamsByType("7v7")).thenReturn(List.of(team));

        mockMvc.perform(get("/api/teams").param("type", "7v7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Lions"));
    }

    @Test
    void getTeams_shouldDefaultTo7v7() throws Exception {
        when(teamService.getTeamsByType("7v7")).thenReturn(List.of());

        mockMvc.perform(get("/api/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        verify(teamService).getTeamsByType("7v7");
    }
}
