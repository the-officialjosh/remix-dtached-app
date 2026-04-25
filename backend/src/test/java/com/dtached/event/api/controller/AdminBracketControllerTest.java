package com.dtached.event.api.controller;

import com.dtached.audit.application.service.AuditService;
import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.application.service.AdminBracketCorrectionService;
import com.dtached.event.domain.entity.BracketCorrection;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.team.domain.entity.Team;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc test for {@link AdminBracketController}.
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminBracketControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private AdminBracketCorrectionService correctionService;
    @Mock private AuditService                  auditService;

    @InjectMocks
    private AdminBracketController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void correctWinner_returns204AndEmitsAudit() throws Exception {
        Team oldWinner = new Team(); oldWinner.setId(10L);
        Team newWinner = new Team(); newWinner.setId(20L);
        BracketNode node = new BracketNode(); node.setId(5L);

        BracketCorrection correction = BracketCorrection.builder()
                .bracketNode(node)
                .oldWinnerTeam(oldWinner)
                .newWinnerTeam(newWinner)
                .reason("scoring fix")
                .build();

        when(correctionService.correctWinner(eq(5L), eq(20L), eq(null), eq("scoring fix")))
                .thenReturn(correction);
        when(auditService.buildSnapshot(any())).thenReturn(new LinkedHashMap<>());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("newWinnerTeamId", 20);
        body.put("reason", "scoring fix");

        mockMvc.perform(patch("/api/admin/bracket/nodes/5/winner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isNoContent());

        ArgumentCaptor<String> action = ArgumentCaptor.forClass(String.class);
        verify(auditService).logAction(
                eq("BRACKET_NODE"), eq(5L), action.capture(),
                eq(null), any(), anyString());
        assertThat(action.getValue()).isEqualTo("WINNER_CORRECTION");
    }

    @Test
    void correctWinner_rejectsMissingNewWinnerTeamId() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reason", "forgot");

        mockMvc.perform(patch("/api/admin/bracket/nodes/5/winner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        verify(correctionService, never()).correctWinner(any(), any(), any(), any());
    }
}
