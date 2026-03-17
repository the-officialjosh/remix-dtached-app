package com.dtached.dtached.controller;

import com.dtached.dtached.dto.AdminTeamUpsertRequest;
import com.dtached.dtached.dto.OnboardingResultDTO;
import com.dtached.dtached.dto.TeamDTO;
import com.dtached.dtached.dto.TeamOnboardingDTO;
import com.dtached.dtached.model.Team;
import com.dtached.dtached.model.TeamStaff;
import com.dtached.dtached.repository.TeamStaffRepository;
import com.dtached.dtached.service.AdminService;
import com.dtached.dtached.service.PaymentService;
import com.dtached.dtached.service.TeamOnboardingService;
import com.dtached.dtached.service.TeamService;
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
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminTeamControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock private AdminService adminService;
    @Mock private TeamService teamService;
    @Mock private TeamOnboardingService teamOnboardingService;
    @Mock private PaymentService paymentService;
    @Mock private TeamStaffRepository teamStaffRepository;
    @InjectMocks private AdminTeamController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllTeams_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Lions").build();
        when(adminService.getAllTeams()).thenReturn(List.of(team));

        mockMvc.perform(get("/api/admin/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Lions"));
    }

    @Test
    void approveTeam_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Lions").build();
        when(adminService.approveTeam(1L)).thenReturn(team);

        mockMvc.perform(put("/api/admin/teams/1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lions"));
    }

    @Test
    void rejectTeam_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).build();
        when(adminService.rejectTeam(1L)).thenReturn(team);

        mockMvc.perform(put("/api/admin/teams/1/reject"))
                .andExpect(status().isOk());
    }

    @Test
    void deleteTeam_shouldReturn200() throws Exception {
        mockMvc.perform(delete("/api/admin/teams/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Team deleted"));
        verify(adminService).deleteTeam(1L);
    }

    @Test
    void restoreTeam_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/teams/1/restore"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Team restored"));
        verify(teamService).restoreTeam(1L);
    }

    @Test
    void regenerateTeamTag_shouldReturn200() throws Exception {
        when(teamService.regenerateTeamTag(1L)).thenReturn("NEW-TAG-123");

        mockMvc.perform(post("/api/admin/teams/1/regenerate-tag"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamTag").value("NEW-TAG-123"));
    }

    @Test
    void removeTeamStaff_shouldReturn200() throws Exception {
        Team team = Team.builder().id(1L).build();
        TeamStaff staff = TeamStaff.builder().id(5L).team(team).build();
        when(teamStaffRepository.findById(5L)).thenReturn(Optional.of(staff));

        mockMvc.perform(delete("/api/admin/teams/1/staff/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Staff removed from team"));
        verify(teamStaffRepository).delete(staff);
    }

    @Test
    void removeTeamStaff_shouldReturn400WrongTeam() throws Exception {
        Team team = Team.builder().id(99L).build();
        TeamStaff staff = TeamStaff.builder().id(5L).team(team).build();
        when(teamStaffRepository.findById(5L)).thenReturn(Optional.of(staff));

        mockMvc.perform(delete("/api/admin/teams/1/staff/5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Staff not on this team"));
    }

    @Test
    void resendProvisioningEmail_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/admin/teams/1/resend-provisioning"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Provisioning email resent"));
        verify(teamOnboardingService).resendProvisioningEmail(1L);
    }

    @Test
    void resendProvisioningEmail_shouldReturn400OnError() throws Exception {
        doThrow(new IllegalArgumentException("Team not provisioned"))
                .when(teamOnboardingService).resendProvisioningEmail(1L);

        mockMvc.perform(post("/api/admin/teams/1/resend-provisioning"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Team not provisioned"));
    }

    @Test
    void getTeamPaymentSummary_shouldReturn200() throws Exception {
        when(paymentService.getTeamPaymentSummary(1L)).thenReturn(Map.of("total", 500));

        mockMvc.perform(get("/api/admin/teams/1/payment-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(500));
    }
}
