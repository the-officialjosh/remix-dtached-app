package com.dtached.coach.api.controller;

import com.dtached.shared.domain.enums.Division;
import com.dtached.coach.api.response.CoachTeamRegistrationsResponse;
import com.dtached.coach.application.service.CoachEventRegistrationService;
import com.dtached.coach.application.service.CoachPaymentDashboardService;
import com.dtached.coach.application.service.CoachService;
import com.dtached.player.api.response.PlayerSummaryDTO;
import com.dtached.team.api.response.TeamDTO;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.dtached.team.application.service.CoachMembershipService;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.application.service.TeamRequestService;
import com.dtached.team.application.service.TeamService;
import com.dtached.player.application.service.PlayerService;

@ExtendWith(MockitoExtension.class)
class CoachControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("coach@test.com", null, List.of());

    @Mock private TeamService teamService;
    @Mock private PlayerService playerService;
    @Mock private TeamRequestService teamRequestService;
    @Mock private TeamOnboardingService teamOnboardingService;
    @Mock private CoachMembershipService coachMembershipService;
    @Mock private CoachService coachService;
    @Mock private CoachPaymentDashboardService coachPaymentDashboardService;
    @Mock private CoachEventRegistrationService coachEventRegistrationService;
    @Mock private UserRepository userRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @InjectMocks private CoachController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getMyTeam_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Lions").build();
        when(teamService.getMyTeam("coach@test.com")).thenReturn(team);

        mockMvc.perform(get("/api/my/team").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lions"));
    }

    @Test
    void updateMyTeam_shouldReturn200() throws Exception {
        TeamDTO team = TeamDTO.builder().id(1L).name("Updated Lions").build();
        when(teamService.updateMyTeam(eq("coach@test.com"), any())).thenReturn(team);

        mockMvc.perform(put("/api/my/team")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated Lions\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Lions"));
    }

    @Test
    void lockRoster_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/my/team/roster/lock").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Roster locked"));
        verify(teamService).lockRoster("coach@test.com");
    }

    @Test
    void unlockRoster_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/my/team/roster/unlock").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Roster unlocked"));
        verify(teamService).unlockRoster("coach@test.com");
    }

    @Test
    void getFreeAgents_shouldReturn200() throws Exception {
        PlayerSummaryDTO player = PlayerSummaryDTO.builder().id(1L).firstName("John").build();
        when(playerService.getRecruitableFreeAgents(null, false, null)).thenReturn(List.of(player));

        mockMvc.perform(get("/api/free-agents").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].firstName").value("John"));
    }

    @Test
    void freeAgentFiltersAreForwardedToRecruiting() throws Exception {
        mockMvc.perform(get("/api/free-agents").principal(AUTH)
                        .param("position", "QB").param("includeUnverified", "true").param("division", "U18"))
                .andExpect(status().isOk());
        verify(playerService).getRecruitableFreeAgents("QB", true, Division.U18);
    }

    @Test
    void sendRequest_shouldReturn201() throws Exception {
        mockMvc.perform(post("/api/team-requests/5").principal(AUTH))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Request sent"));
        verify(teamRequestService).sendRequest("coach@test.com", 5L);
    }

    @Test
    void getMyRequests_shouldReturn200() throws Exception {
        when(teamRequestService.getPlayerRequests("coach@test.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/my/requests").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void acceptRequest_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/team-requests/1/accept").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request accepted — you're on the team!"));
        verify(teamRequestService).acceptRequest("coach@test.com", 1L);
    }

    @Test
    void rejectRequest_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/team-requests/1/reject").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Request rejected"));
    }

    @Test
    void releasePlayer_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/my/team/players/5").principal(AUTH))
                .andExpect(status().isNoContent());
        verify(playerService).releasePlayer("coach@test.com", 5L);
    }

    @Test
    void archiveTeam_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/my/team/archive").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Team archived. Contact admin to restore."));
        verify(teamService).archiveTeam("coach@test.com");
    }

    // ─── #846 — getTeamRegistrationsWithPayments ──────────────────────────────

    @Test
    void getTeamRegistrationsWithPayments_returnsPaymentSummaryAndRows() throws Exception {
        CoachTeamRegistrationsResponse.Summary summary =
                new CoachTeamRegistrationsResponse.Summary(3, 1, 2, 0);
        CoachTeamRegistrationsResponse response =
                new CoachTeamRegistrationsResponse(List.of(), summary);

        when(coachEventRegistrationService.listForTeam(7L, "coach@test.com", null))
                .thenReturn(response);

        mockMvc.perform(get("/api/my/coach/teams/7/registrations").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalRegistrations").value(3))
                .andExpect(jsonPath("$.summary.paid").value(1))
                .andExpect(jsonPath("$.summary.unpaid").value(2))
                .andExpect(jsonPath("$.summary.refunded").value(0));

        verify(coachEventRegistrationService).listForTeam(7L, "coach@test.com", null);
    }

    @Test
    void getTeamRegistrationsWithPayments_passesPaymentStatusFilter() throws Exception {
        CoachTeamRegistrationsResponse.Summary summary =
                new CoachTeamRegistrationsResponse.Summary(3, 1, 2, 0);
        CoachTeamRegistrationsResponse response =
                new CoachTeamRegistrationsResponse(List.of(), summary);

        when(coachEventRegistrationService.listForTeam(7L, "coach@test.com", "UNPAID"))
                .thenReturn(response);

        mockMvc.perform(get("/api/my/coach/teams/7/registrations")
                        .param("paymentStatus", "UNPAID")
                        .principal(AUTH))
                .andExpect(status().isOk());

        verify(coachEventRegistrationService).listForTeam(7L, "coach@test.com", "UNPAID");
    }
}
