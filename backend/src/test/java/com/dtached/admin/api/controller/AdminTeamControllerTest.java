package com.dtached.admin.api.controller;

import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.admin.application.service.AdminOnboardingService;
import com.dtached.admin.application.service.AdminTeamService;
import com.dtached.admin.application.service.AdminUserService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.application.service.TeamService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.dtached.team.domain.entity.Team;

@ExtendWith(MockitoExtension.class)
class AdminTeamControllerTest {

    private MockMvc mockMvc;

    @Mock private AdminTeamService adminTeamService;
    @Mock private AdminUserService adminUserService;
    @Mock private TeamService teamService;
    @Mock private TeamOnboardingService teamOnboardingService;
    @Mock private AdminOnboardingService adminOnboardingService;
    @Mock private TeamProvisioningFacade teamProvisioningFacade;
    @Mock private PaymentQueryService paymentQueryService;
    @InjectMocks private AdminTeamController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getAllTeams_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Lions").build();
        when(adminTeamService.getAllTeams()).thenReturn(List.of(team));

        mockMvc.perform(get("/api/admin/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Lions"));
    }

    @Test
    void approveTeam_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Lions").build();
        when(adminTeamService.approveTeam(1L)).thenReturn(team);

        mockMvc.perform(put("/api/admin/teams/1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lions"));
    }

    @Test
    void rejectTeam_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).build();
        when(adminTeamService.rejectTeam(1L)).thenReturn(team);

        mockMvc.perform(put("/api/admin/teams/1/reject"))
                .andExpect(status().isOk());
    }

    @Test
    void deleteTeam_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/admin/teams/1"))
                .andExpect(status().isNoContent());
        verify(adminTeamService).deleteTeam(1L);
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
    void removeTeamStaff_shouldReturn204() throws Exception {
        doNothing().when(adminTeamService).removeTeamStaff(1L, 5L);

        mockMvc.perform(delete("/api/admin/teams/1/staff/5"))
                .andExpect(status().isNoContent());
        verify(adminTeamService).removeTeamStaff(1L, 5L);
    }

    @Test
    void removeTeamStaff_shouldReturn400WrongTeam() throws Exception {
        doThrow(new IllegalArgumentException("Staff not on this team"))
                .when(adminTeamService).removeTeamStaff(1L, 5L);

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
        when(paymentQueryService.getTeamPaymentSummary(1L)).thenReturn(Map.of("total", 500));

        mockMvc.perform(get("/api/admin/teams/1/payment-summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(500));
    }

    @Test
    void provisionTeam_shouldRouteThroughFacadeAndReturn201() throws Exception {
        ProvisionedTeam result = new ProvisionedTeam(
                10L, "Lions", "DTX-ABC",
                20L, 30L, "LION-P-0001",
                "coach@test.com", "tempPw", true);
        when(teamProvisioningFacade.provision(any(TeamProvisioningCommand.class))).thenReturn(result);

        String body = "{\"teamName\":\"Lions\",\"coachEmail\":\"coach@test.com\",\"city\":\"Montreal\"}";
        mockMvc.perform(post("/api/admin/teams/onboard")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.teamId").value(10))
                .andExpect(jsonPath("$.teamTag").value("DTX-ABC"))
                .andExpect(jsonPath("$.divisionInviteCode").value("LION-P-0001"))
                .andExpect(jsonPath("$.coachTempPassword").value("tempPw"));

        ArgumentCaptor<TeamProvisioningCommand> captor =
                ArgumentCaptor.forClass(TeamProvisioningCommand.class);
        verify(teamProvisioningFacade).provision(captor.capture());
        TeamProvisioningCommand cmd = captor.getValue();
        assertThat(cmd.team().name()).isEqualTo("Lions");
        assertThat(cmd.team().city()).isEqualTo("Montreal");
        assertThat(cmd.coach().email()).isEqualTo("coach@test.com");
        assertThat(cmd.context().source()).isEqualTo(
                com.dtached.team.application.provisioning.ProvisioningContext.Source.ADMIN_DIRECT);
    }

    @Test
    void approveOnboardingRequest_shouldRouteThroughAdminOnboardingService() throws Exception {
        // Controller is now thin — atomic approve+mark lives in AdminOnboardingService
        // (see #371). Transactional semantics are exercised by
        // AdminOnboardingServiceIntegrationTest.
        ProvisionedTeam result = new ProvisionedTeam(
                42L, "Tigers", "DTX-TIG",
                55L, 66L, "TIG-P-0001",
                "t@x.com", "pw", true);
        when(adminOnboardingService.approveAndMark(eq(7L), any())).thenReturn(result);

        mockMvc.perform(put("/api/admin/onboarding-requests/7/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamId").value(42))
                .andExpect(jsonPath("$.teamTag").value("DTX-TIG"));

        verify(adminOnboardingService).approveAndMark(eq(7L), any());
    }

    @Test
    void approveOnboardingRequest_shouldReturn400WhenServiceRejectsNonPending() throws Exception {
        when(adminOnboardingService.approveAndMark(eq(7L), any()))
                .thenThrow(new IllegalStateException("Request is not pending"));

        mockMvc.perform(put("/api/admin/onboarding-requests/7/approve"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request is not pending"));

        verify(teamProvisioningFacade, never()).provision(any());
    }
}
