package com.dtached.admin.api.controller;

import com.dtached.admin.api.response.OperationsOverviewDTO;
import com.dtached.audit.api.response.RosterMovementDTO;
import com.dtached.team.api.response.TeamRequestDTO;
import com.dtached.admin.application.service.AdminOperationsService;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.EmailPort;
import com.dtached.event.application.service.MatchingService;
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

import com.dtached.config.GlobalExceptionHandler;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.dtached.auth.domain.entity.User;

@ExtendWith(MockitoExtension.class)
class AdminOperationsControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private AdminOperationsService adminOperationsService;
    @Mock private MatchingService matchingService;
    @Mock private EmailPort emailPort;
    @Mock private AuditService auditService;
    @InjectMocks private AdminOperationsController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ── Support Reply ──

    @Test
    void sendSupportReply_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/admin/support/reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "to", "user@test.com",
                                "recipientName", "Test User",
                                "replyBody", "Your issue has been resolved"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Reply sent to user@test.com"));
        verify(emailPort).sendAdminReply(eq("user@test.com"), eq("Test User"), any(), any(), eq("Your issue has been resolved"));
    }

    @Test
    void sendSupportReply_shouldReturn400WhenMissingFields() throws Exception {
        mockMvc.perform(post("/api/admin/support/reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"to\":\"\",\"replyBody\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("One or more fields are invalid"));
    }

    // ── Request Approvals ──

    @Test
    void getPendingRequests_shouldReturn200() throws Exception {
        when(adminOperationsService.getPendingRequests()).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void approveJoinRequest_shouldReturn200() throws Exception {
        doNothing().when(adminOperationsService).approveRequest(1L);

        mockMvc.perform(put("/api/admin/requests/1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request approved"));
        verify(adminOperationsService).approveRequest(1L);
    }

    @Test
    void rejectRequest_shouldReturn200() throws Exception {
        doNothing().when(adminOperationsService).rejectRequest(1L);

        mockMvc.perform(put("/api/admin/requests/1/reject"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request rejected"));
        verify(adminOperationsService).rejectRequest(1L);
    }

    // ── Match Approvals ──

    @Test
    void getMutualMatches_shouldReturn200() throws Exception {
        when(matchingService.getMutualMatches()).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void approveMatch_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/matches/1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Match approved — player assigned to team"));
        verify(matchingService).adminApproveMatch(1L);
    }

    @Test
    void rejectMatch_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/matches/1/reject"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Match rejected"));
        verify(matchingService).adminRejectMatch(1L);
    }

    // ── Platform Settings ──

    @Test
    void getSettings_shouldReturn200() throws Exception {
        when(adminOperationsService.getAllSettings())
                .thenReturn(Map.of("registration_open", "true"));

        mockMvc.perform(get("/api/admin/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registration_open").value("true"));
    }

    @Test
    void updateSettings_shouldReturn200() throws Exception {
        doNothing().when(adminOperationsService).updateSettings(any());

        mockMvc.perform(put("/api/admin/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settings\":{\"registration_open\":\"false\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Settings updated"));
        verify(adminOperationsService).updateSettings(any());
    }

    // ── Roster Movements ──

    @Test
    void getRosterMovements_shouldReturn200() throws Exception {
        when(adminOperationsService.getRosterMovements()).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/roster-movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // ── Operations Overview (issue #799) ──

    @Test
    void getOperationsOverview_shouldReturnEnvelopeWithAllWidgetKeys() throws Exception {
        when(adminOperationsService.getOperationsOverview())
                .thenReturn(OperationsOverviewDTO.builder().build());

        mockMvc.perform(get("/api/admin/ops/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrations").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.teams").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.roster").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.payments").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.schedule").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.games").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.checkin").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.media").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.performers").value(org.hamcrest.Matchers.nullValue()));
        verify(adminOperationsService).getOperationsOverview();
    }

    @Test
    void getOperationsOverview_surfacesRegistrationCountsWhenPresent() throws Exception {
        when(adminOperationsService.getOperationsOverview())
                .thenReturn(OperationsOverviewDTO.builder()
                        .registrations(com.dtached.admin.api.response.RegistrationCountsDTO.builder()
                                .total(3L)
                                .byEvent(List.of())
                                .build())
                        .build());

        mockMvc.perform(get("/api/admin/ops/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrations.total").value(3))
                .andExpect(jsonPath("$.registrations.byEvent").isArray());
    }
}
