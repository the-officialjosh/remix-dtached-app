package com.dtached.event.api.controller;

import com.dtached.audit.application.service.AuditService;
import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.application.service.StandingsService;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.infrastructure.mapper.StandingsMapper;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc test for {@link AdminStandingsController}.
 *
 * <p>Issue #753 — Tournament v2 B.6.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminStandingsControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private StandingsService standingsService;
    @Mock private StandingsMapper  standingsMapper;
    @Mock private AuditService     auditService;

    @InjectMocks
    private AdminStandingsController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void overrideSeed_returns200AndEmitsAudit() throws Exception {
        StandingsEntry saved = new StandingsEntry();
        saved.setSeed(1);
        saved.setManualSeedOverride(true);

        when(standingsService.overrideSeed(eq(42L), eq(1), eq("manual call")))
                .thenReturn(saved);

        StandingsRowDTO dto = StandingsRowDTO.builder()
                .teamId(10L).teamName("Alpha").seed(1).manualSeedOverride(true).build();
        when(standingsMapper.toRowDTO(saved)).thenReturn(dto);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("newSeed", 1);
        body.put("reason", "manual call");
        // Stub audit snapshot builder to return any non-null map.
        when(auditService.buildSnapshot(any())).thenReturn(new LinkedHashMap<>());

        mockMvc.perform(patch("/api/admin/standings/42/seed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seed").value(1))
                .andExpect(jsonPath("$.manualSeedOverride").value(true));

        ArgumentCaptor<String> actionCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditService).logAction(
                eq("STANDINGS_ENTRY"), eq(42L), actionCaptor.capture(),
                eq(null), any(), anyString());
        assertThat(actionCaptor.getValue()).isEqualTo("SEED_OVERRIDE");
    }

    @Test
    void overrideSeed_rejectsMissingNewSeed() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("reason", "forgot the seed");

        mockMvc.perform(patch("/api/admin/standings/42/seed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        verify(standingsService, never()).overrideSeed(any(), any(), any());
    }

    @Test
    void overrideSeed_rejectsSeedBelowOne() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("newSeed", 0);

        mockMvc.perform(patch("/api/admin/standings/42/seed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }
}
