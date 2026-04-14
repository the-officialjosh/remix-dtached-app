package com.dtached.controller;

import com.dtached.dto.TeamDTO;
import com.dtached.model.Team;
import com.dtached.model.TeamStaff;
import com.dtached.provisioning.ProvisionedTeam;
import com.dtached.provisioning.TeamProvisioningCommand;
import com.dtached.provisioning.TeamProvisioningFacade;
import com.dtached.repository.TeamStaffRepository;
import com.dtached.repository.UserRepository;
import com.dtached.service.AdminService;
import com.dtached.service.PaymentQueryService;
import com.dtached.service.TeamOnboardingService;
import com.dtached.service.TeamService;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminTeamControllerTest {

    private MockMvc mockMvc;

    @Mock private AdminService adminService;
    @Mock private TeamService teamService;
    @Mock private TeamOnboardingService teamOnboardingService;
    @Mock private TeamProvisioningFacade teamProvisioningFacade;
    @Mock private PaymentQueryService paymentQueryService;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private com.dtached.repository.TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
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
                com.dtached.provisioning.ProvisioningContext.Source.ADMIN_DIRECT);
    }

    @Test
    void approveOnboardingRequest_shouldRouteThroughFacade() throws Exception {
        var request = com.dtached.model.TeamOnboardingRequest.builder()
                .id(7L).teamName("Tigers").coachEmail("t@x.com")
                .city("Laval").provinceState("QC").status("APPLIED").build();
        when(teamOnboardingService.getAllRequests()).thenReturn(List.of(request));

        ProvisionedTeam result = new ProvisionedTeam(
                42L, "Tigers", "DTX-TIG",
                55L, 66L, "TIG-P-0001",
                "t@x.com", "pw", true);
        when(teamProvisioningFacade.provision(any(TeamProvisioningCommand.class))).thenReturn(result);
        when(teamRepository.findById(42L)).thenReturn(Optional.of(Team.builder().id(42L).build()));

        mockMvc.perform(put("/api/admin/onboarding-requests/7/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamId").value(42));

        ArgumentCaptor<TeamProvisioningCommand> captor =
                ArgumentCaptor.forClass(TeamProvisioningCommand.class);
        verify(teamProvisioningFacade).provision(captor.capture());
        TeamProvisioningCommand cmd = captor.getValue();
        assertThat(cmd.team().name()).isEqualTo("Tigers");
        assertThat(cmd.team().provinceState()).isEqualTo("QC");
        assertThat(cmd.context().source()).isEqualTo(
                com.dtached.provisioning.ProvisioningContext.Source.ONBOARDING_REQUEST_APPROVAL);
        assertThat(cmd.context().idempotencyKey()).isEqualTo("onboarding-req-7");

        verify(teamOnboardingService).markRequestApproved(eq(7L), any(Team.class));
    }

    @Test
    void approveOnboardingRequest_shouldRejectNonPending() throws Exception {
        var request = com.dtached.model.TeamOnboardingRequest.builder()
                .id(7L).teamName("Tigers").coachEmail("t@x.com").status("REJECTED").build();
        when(teamOnboardingService.getAllRequests()).thenReturn(List.of(request));

        mockMvc.perform(put("/api/admin/onboarding-requests/7/approve"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request is not pending"));

        verify(teamProvisioningFacade, never()).provision(any());
    }
}
