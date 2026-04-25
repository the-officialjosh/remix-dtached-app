package com.dtached.event.api.controller;

import com.dtached.audit.application.service.AuditService;
import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.application.service.BracketGenerationOrchestrator;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.mapper.BracketMapper;
import com.dtached.event.infrastructure.mapper.StandingsMapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc test for {@link AdminEventBracketController}.
 *
 * <p>Issue #774 — Tournament v2 B.11.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminEventBracketControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private BracketGenerationOrchestrator orchestrator;
    @Mock private StandingsMapper               standingsMapper;
    @Mock private BracketMapper                 bracketMapper;
    @Mock private AuditService                  auditService;

    @InjectMocks
    private AdminEventBracketController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void recomputeStandings_returns200() throws Exception {
        StandingsEntry row = new StandingsEntry();
        when(orchestrator.recomputeStandingsAndSeeds(42L)).thenReturn(List.of(row));
        when(standingsMapper.toRowDTO(row)).thenReturn(StandingsRowDTO.builder().seed(1).build());
        when(auditService.buildSnapshot(any())).thenReturn(new LinkedHashMap<>());

        mockMvc.perform(post("/api/admin/events/42/standings/recompute"))
                .andExpect(status().isOk());

        verify(orchestrator).recomputeStandingsAndSeeds(42L);
        verify(auditService).logAction(
                eq("TOURNAMENT_EVENT"), eq(42L), eq("STANDINGS_RECOMPUTE"),
                eq(null), any(), any());
    }

    @Test
    void generateBracket_returns201() throws Exception {
        Bracket bracket = new Bracket();
        when(orchestrator.generateBracket(eq(42L), eq(BracketType.SINGLE_ELIM), any()))
                .thenReturn(bracket);
        when(bracketMapper.toDTO(bracket)).thenReturn(new BracketResponseDTO());
        when(auditService.buildSnapshot(any())).thenReturn(new LinkedHashMap<>());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bracketType", "SINGLE_ELIM");
        body.put("seededTeamIds", List.of(1, 2, 3, 4));

        mockMvc.perform(post("/api/admin/events/42/bracket/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());

        verify(auditService).logAction(
                eq("TOURNAMENT_EVENT"), eq(42L), eq("BRACKET_GENERATE"),
                eq(null), any(), any());
    }

    @Test
    void generateBracket_rejectsMissingBracketType() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("seededTeamIds", List.of(1, 2, 3, 4));

        mockMvc.perform(post("/api/admin/events/42/bracket/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        verify(orchestrator, never()).generateBracket(any(), any(), any());
    }
}
