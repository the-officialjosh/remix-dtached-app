package com.dtached.admin.api.controller;

import com.dtached.admin.api.request.AdminPlayerUpsertRequest;
import com.dtached.player.api.response.PlayerDTO;
import com.dtached.player.infrastructure.mapper.PlayerMapper;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.admin.application.service.AdminPlayerService;
import com.dtached.audit.application.service.AuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.dtached.player.domain.entity.Player;

/**
 * Status-code regression tests for AdminPlayerController — pinning the 201/204
 * codes introduced in PR #457. Updated to reflect service-layer delegation (Wave 3A-1).
 */
@ExtendWith(MockitoExtension.class)
class AdminPlayerControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken("admin@test.com", null, List.of());

    @Mock private AdminPlayerService adminPlayerService;
    @Mock private AuditService auditService;
    @Mock private PlayerMapper playerMapper;
    @InjectMocks private AdminPlayerController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    // ── POST /api/admin/players → 201 CREATED ──

    @Test
    void createPlayer_shouldReturn201() throws Exception {
        AdminPlayerUpsertRequest req = AdminPlayerUpsertRequest.builder()
                .firstName("Josh")
                .lastName("Smith")
                .build();
        PlayerDTO created = PlayerDTO.builder().id(1L).name("Josh Smith").build();
        when(adminPlayerService.createPlayer(any(AdminPlayerUpsertRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/admin/players")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    // ── DELETE /api/admin/players/{id} → 204 NO_CONTENT ──

    @Test
    void deletePlayer_shouldReturn204() throws Exception {
        doNothing().when(adminPlayerService).deletePlayer(5L);

        mockMvc.perform(delete("/api/admin/players/5"))
                .andExpect(status().isNoContent());

        verify(adminPlayerService).deletePlayer(5L);
    }

    // ── POST /api/admin/players/{id}/verify → 200 ──

    @Test
    void graceVerifyPlayer_shouldReturn200() throws Exception {
        doNothing().when(adminPlayerService).graceVerifyPlayer(3L);

        mockMvc.perform(post("/api/admin/players/3/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Player verified (grace)"));
    }

    // ── PUT /api/admin/pricing-tiers/{id} → 200 ──

    @Test
    void updatePricingTier_shouldReturn200() throws Exception {
        PricingTier tier = PricingTier.builder().id(1L).name("Standard").priceCents(5000).build();
        when(adminPlayerService.updatePricingTier(eq(1L), any())).thenReturn(tier);

        mockMvc.perform(put("/api/admin/pricing-tiers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priceCents\":5000}"))
                .andExpect(status().isOk());

        verify(adminPlayerService).updatePricingTier(eq(1L), any());
    }

    @Test
    void updatePricingTier_shouldReturn400OnNegativePrice() throws Exception {
        mockMvc.perform(put("/api/admin/pricing-tiers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priceCents\":-100}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminPlayerService);
    }

    // ── PUT /api/admin/{playerId}/waiver-status → 200 ──

    @Test
    void overrideWaiverStatus_shouldReturn200() throws Exception {
        doNothing().when(adminPlayerService).overrideWaiverStatus(eq(2L), eq("SIGNED"), any());

        mockMvc.perform(put("/api/admin/2/waiver-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SIGNED\"}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Waiver status updated to SIGNED"));
    }

    @Test
    void overrideWaiverStatus_shouldReturn400WhenStatusMissing() throws Exception {
        mockMvc.perform(put("/api/admin/2/waiver-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminPlayerService);
    }

    @Test
    void overrideWaiverStatus_shouldReturn400OnUnknownStatus() throws Exception {
        mockMvc.perform(put("/api/admin/2/waiver-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BOGUS\"}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminPlayerService);
    }

    // ── PUT /api/admin/{playerId}/verify → 200 ──

    @Test
    void forceVerifyPlayer_shouldReturn200() throws Exception {
        doNothing().when(adminPlayerService).forceVerifyPlayer(eq(4L), any());

        mockMvc.perform(put("/api/admin/4/verify").principal(ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Player verified"));
    }
}
