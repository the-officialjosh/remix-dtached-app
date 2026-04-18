package com.dtached.team.api.controller;

import com.dtached.team.domain.entity.TeamNeed;
import com.dtached.team.application.service.TeamNeedService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Status-code regression tests for TeamNeedController — pinning the 204
 * DELETE code introduced in PR #457.
 */
@ExtendWith(MockitoExtension.class)
class TeamNeedControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private TeamNeedService teamNeedService;
    @InjectMocks private TeamNeedController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    // ── DELETE /api/team-needs/{id} → 204 NO_CONTENT ──

    @Test
    void removeNeed_shouldReturn204() throws Exception {
        doNothing().when(teamNeedService).removeNeed(99L);

        mockMvc.perform(delete("/api/team-needs/99"))
                .andExpect(status().isNoContent());

        verify(teamNeedService).removeNeed(99L);
    }

    // ── POST /api/teams/{teamId}/needs → 201 CREATED ──

    @Test
    void addNeed_shouldReturn201() throws Exception {
        TeamNeed need = new TeamNeed();
        need.setId(1L);
        need.setPosition("QB");
        need.setCount(2);
        when(teamNeedService.addNeed(eq(5L), eq("QB"), eq(2))).thenReturn(need);

        mockMvc.perform(post("/api/teams/5/needs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("position", "QB", "count", 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value("QB"));
    }
}
