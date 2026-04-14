package com.dtached.controller;

import com.dtached.dto.EventDTO;
import com.dtached.dto.EventPackageDTO;
import com.dtached.service.EventService;
import com.dtached.service.registration.RegistrationHandle;
import com.dtached.service.registration.RegistrationIntent;
import com.dtached.service.registration.RegistrationService;
import com.dtached.service.registration.RegistrationView;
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

@ExtendWith(MockitoExtension.class)
class EventControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("coach@test.com", null, List.of());

    @Mock private EventService eventService;
    @Mock private RegistrationService registrationService;
    @InjectMocks private EventController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void getPublishedEvents_shouldReturn200() throws Exception {
        EventDTO event = EventDTO.builder().id(1L).name("Summer Cup").build();
        when(eventService.getPublishedEvents()).thenReturn(List.of(event));

        mockMvc.perform(get("/api/events/published"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Summer Cup"));
    }

    @Test
    void getEvent_shouldReturn200() throws Exception {
        when(eventService.getEvent(1L)).thenReturn(Map.of("id", 1, "name", "Summer Cup"));

        mockMvc.perform(get("/api/events/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Summer Cup"));
    }

    @Test
    void getEvent_shouldReturn404WhenNotFound() throws Exception {
        when(eventService.getEvent(999L)).thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(get("/api/events/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getAllEvents_shouldReturn200() throws Exception {
        when(eventService.getAllEvents()).thenReturn(List.of());

        mockMvc.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void createEvent_shouldReturn200() throws Exception {
        EventDTO event = EventDTO.builder().id(1L).name("Fall Classic").build();
        when(eventService.createEvent(any())).thenReturn(event);

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fall Classic\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Fall Classic"));
    }

    @Test
    void deleteEvent_shouldReturn200() throws Exception {
        mockMvc.perform(delete("/api/events/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Event deleted"));
        verify(eventService).deleteEvent(1L);
    }

    @Test
    void getPackages_shouldReturn200() throws Exception {
        EventPackageDTO pkg = EventPackageDTO.builder().id(1L).name("Gold").build();
        when(eventService.getPackages(1L)).thenReturn(List.of(pkg));

        mockMvc.perform(get("/api/events/1/packages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Gold"));
    }

    @Test
    void registerTeam_shouldReturn200() throws Exception {
        RegistrationView.TeamView view = new RegistrationView.TeamView(
                100L, 1L, "Summer Cup", "PENDING", "UNPAID", "2026-01-15T10:00",
                7L, "Hawks", null, null, 11L, "Gold",
                false, 0, 0, null, List.of());
        when(registrationService.register(any(RegistrationIntent.class), eq("coach@test.com")))
                .thenReturn(view);

        mockMvc.perform(post("/api/events/1/register")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":7,\"packageId\":11}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.kind").value("TEAM"))
                .andExpect(jsonPath("$.teamName").value("Hawks"));
    }

    @Test
    void registerTeam_shouldReturn400OnBusinessError() throws Exception {
        when(registrationService.register(any(RegistrationIntent.class), eq("coach@test.com")))
                .thenThrow(new IllegalStateException("Team is already registered for this event"));

        mockMvc.perform(post("/api/events/1/register")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":7,\"packageId\":11}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Team is already registered for this event"));
    }

    @Test
    void registerTeam_shouldReturn400OnMissingTeamId() throws Exception {
        mockMvc.perform(post("/api/events/1/register")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packageId\":11}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerPlayer_shouldReturn200() throws Exception {
        RegistrationView.IndividualView view = new RegistrationView.IndividualView(
                500L, 1L, "Summer Cup", "PENDING", "TEAM_MANAGED", "2026-01-15T10:00",
                77L, "Jane Doe", null, null, 12L, "Player Entry",
                "L", "M", null, "SKILLS", false, null, null);
        when(registrationService.register(any(RegistrationIntent.class), eq("coach@test.com")))
                .thenReturn(view);

        mockMvc.perform(post("/api/events/1/register/player")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jerseySize\":\"L\",\"shortsSize\":\"M\",\"category\":\"SKILLS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.kind").value("INDIVIDUAL"))
                .andExpect(jsonPath("$.jerseySize").value("L"));
    }

    @Test
    void updateRegistrationStatus_dispatchesTeamHandle() throws Exception {
        RegistrationView.TeamView view = new RegistrationView.TeamView(
                1L, 1L, "Summer Cup", "ACCEPTED", "UNPAID", "2026-01-15T10:00",
                7L, "Hawks", null, null, null, null,
                false, 0, 0, null, List.of());
        when(registrationService.transition(eq(RegistrationHandle.team(1L)), eq("ACCEPTED"), eq("coach@test.com")))
                .thenReturn(view);

        mockMvc.perform(put("/api/events/registrations/1/status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void updatePlayerRegStatus_dispatchesIndividualHandle() throws Exception {
        RegistrationView.IndividualView view = new RegistrationView.IndividualView(
                500L, 1L, "Summer Cup", "ACCEPTED", "TEAM_MANAGED", "2026-01-15T10:00",
                77L, "Jane Doe", null, null, null, null,
                null, null, null, null, false, null, null);
        when(registrationService.transition(eq(RegistrationHandle.individual(500L)), eq("ACCEPTED"), eq("coach@test.com")))
                .thenReturn(view);

        mockMvc.perform(put("/api/events/player-registrations/500/status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("INDIVIDUAL"));
    }

    @Test
    void getMyRegistrations_returnsListWithKindDiscriminator() throws Exception {
        RegistrationView.IndividualView iv = new RegistrationView.IndividualView(
                500L, 1L, "Summer Cup", "PENDING", "TEAM_MANAGED", "2026-01-15T10:00",
                77L, "Jane Doe", null, null, null, null,
                null, null, null, null, false, null, null);
        RegistrationView.TeamAssignedView ta = new RegistrationView.TeamAssignedView(
                200L, 43L, "Fall Classic", "ACCEPTED", "TEAM_MANAGED", "2026-01-15T10:00",
                7L, "Hawks", null, null);
        when(registrationService.listForUser("coach@test.com")).thenReturn(List.of(iv, ta));

        mockMvc.perform(get("/api/events/my-registrations").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].kind").value("INDIVIDUAL"))
                .andExpect(jsonPath("$[1].kind").value("TEAM_ASSIGNED"));
    }

    @Test
    void getMyRegistrations_emptyListReturns200() throws Exception {
        when(registrationService.listForUser("coach@test.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/events/my-registrations").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void deleteDivision_shouldReturn200() throws Exception {
        mockMvc.perform(delete("/api/events/divisions/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Division deleted"));
        verify(eventService).deleteDivision(1L);
    }

    @Test
    void deletePackage_shouldReturn200() throws Exception {
        mockMvc.perform(delete("/api/events/packages/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Package deleted"));
        verify(eventService).deletePackage(1L);
    }
}
