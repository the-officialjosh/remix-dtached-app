package com.dtached.dtached.controller;

import com.dtached.dtached.dto.PlayerInterestDTO;
import com.dtached.dtached.dto.RosterMovementDTO;
import com.dtached.dtached.dto.TeamRequestDTO;
import com.dtached.dtached.model.PlatformSetting;
import com.dtached.dtached.model.PlayerInterest;
import com.dtached.dtached.model.RosterMovement;
import com.dtached.dtached.model.TeamRequest;
import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.repository.PlatformSettingRepository;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.RosterMovementRepository;
import com.dtached.dtached.repository.TeamRequestRepository;
import com.dtached.dtached.service.AuditService;
import com.dtached.dtached.service.EmailService;
import com.dtached.dtached.service.MatchingService;
import com.dtached.dtached.service.TransferService;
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
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminOperationsControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private TeamRequestRepository teamRequestRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private MatchingService matchingService;
    @Mock private TransferService transferService;
    @Mock private PlatformSettingRepository platformSettingRepository;
    @Mock private RosterMovementRepository rosterMovementRepository;
    @Mock private EmailService emailService;
    @Mock private AuditService auditService;
    @InjectMocks private AdminOperationsController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    // ── Support Reply ──

    @Test
    void sendSupportReply_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/admin/support/reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "to", "user@test.com",
                                "recipientName", "Test User",
                                "replyBody", "Your issue has been resolved"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Reply sent to user@test.com"));
        verify(emailService).sendAdminReply(eq("user@test.com"), eq("Test User"), any(), any(), eq("Your issue has been resolved"));
    }

    @Test
    void sendSupportReply_shouldReturn400WhenMissingFields() throws Exception {
        mockMvc.perform(post("/api/admin/support/reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"to\":\"\",\"replyBody\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Email and reply body are required"));
    }

    // ── Request Approvals ──

    @Test
    void getPendingRequests_shouldReturn200() throws Exception {
        when(teamRequestRepository.findByStatus("PENDING")).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void approveJoinRequest_shouldReturn200() throws Exception {
        Player player = new Player();
        Team team = new Team();
        TeamRequest request = new TeamRequest();
        request.setId(1L);
        request.setRequestType("JOIN");
        request.setPlayer(player);
        request.setTeam(team);
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        mockMvc.perform(put("/api/admin/requests/1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request approved"));
        verify(playerRepository).save(player);
        verify(teamRequestRepository).save(request);
    }

    @Test
    void approveTransferRequest_shouldReturn200() throws Exception {
        TeamRequest request = new TeamRequest();
        request.setId(2L);
        request.setRequestType("TRANSFER");
        when(teamRequestRepository.findById(2L)).thenReturn(Optional.of(request));

        mockMvc.perform(put("/api/admin/requests/2/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request approved"));
        verify(transferService).approveTransfer(2L);
    }

    @Test
    void rejectRequest_shouldReturn200() throws Exception {
        TeamRequest request = new TeamRequest();
        request.setId(1L);
        request.setRequestType("JOIN");
        when(teamRequestRepository.findById(1L)).thenReturn(Optional.of(request));

        mockMvc.perform(put("/api/admin/requests/1/reject"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request rejected"));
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
        PlatformSetting setting = PlatformSetting.builder()
                .settingKey("registration_open").settingValue("true").build();
        when(platformSettingRepository.findAll()).thenReturn(List.of(setting));

        mockMvc.perform(get("/api/admin/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registration_open").value("true"));
    }

    @Test
    void updateSettings_shouldReturn200() throws Exception {
        when(platformSettingRepository.findById("registration_open"))
                .thenReturn(Optional.of(PlatformSetting.builder()
                        .settingKey("registration_open").settingValue("true").build()));

        mockMvc.perform(put("/api/admin/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registration_open\":\"false\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Settings updated"));
        verify(platformSettingRepository).save(any(PlatformSetting.class));
    }

    // ── Roster Movements ──

    @Test
    void getRosterMovements_shouldReturn200() throws Exception {
        when(rosterMovementRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());

        mockMvc.perform(get("/api/admin/roster-movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
