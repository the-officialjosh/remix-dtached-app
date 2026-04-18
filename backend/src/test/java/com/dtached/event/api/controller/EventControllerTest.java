package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.EventDTO;
import com.dtached.event.api.response.EventPackageDTO;
import com.dtached.event.application.service.EventService;
import com.dtached.registration.domain.value.RegistrationHandle;
import com.dtached.registration.domain.value.RegistrationIntent;
import com.dtached.registration.application.service.RegistrationService;
import com.dtached.registration.domain.value.RegistrationView;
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
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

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
        // Register GlobalExceptionHandler so IllegalArgumentException → 400 is exercised
        // in the date-validation controller tests (mirrors production Spring MVC wiring).
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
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
    void createEvent_shouldReturn201() throws Exception {
        EventDTO event = EventDTO.builder().id(1L).name("Fall Classic").build();
        when(eventService.createEvent(any())).thenReturn(event);

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fall Classic\",\"startDate\":\"2026-09-10\",\"endDate\":\"2026-09-11\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Fall Classic"));
    }

    @Test
    void deleteEvent_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/events/1"))
                .andExpect(status().isNoContent());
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
    void registerTeam_shouldReturn201() throws Exception {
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
                .andExpect(status().isCreated())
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
    void registerPlayer_shouldReturn201() throws Exception {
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
                .andExpect(status().isCreated())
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
    void deleteDivision_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/events/divisions/1"))
                .andExpect(status().isNoContent());
        verify(eventService).deleteDivision(1L);
    }

    @Test
    void deletePackage_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/events/packages/1"))
                .andExpect(status().isNoContent());
        verify(eventService).deletePackage(1L);
    }

    // ─── date validation — HTTP layer (#464) ───

    /**
     * #464: POST /api/events with startDate after endDate must return 400.
     * GlobalExceptionHandler maps IllegalArgumentException → 400.
     */
    @Test
    void createEvent_returns400_whenStartDateAfterEndDate() throws Exception {
        when(eventService.createEvent(any()))
                .thenThrow(new IllegalArgumentException(
                        "startDate (2026-07-20) must be on or before endDate (2026-07-15)"));

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bad Dates\",\"startDate\":\"2026-07-20\",\"endDate\":\"2026-07-15\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "startDate (2026-07-20) must be on or before endDate (2026-07-15)"));
    }

    /**
     * #464: POST /api/events with registrationDeadline after startDate must return 400.
     */
    @Test
    void createEvent_returns400_whenRegistrationDeadlineAfterStartDate() throws Exception {
        when(eventService.createEvent(any()))
                .thenThrow(new IllegalArgumentException(
                        "registrationDeadline (2026-07-16) must be on or before startDate (2026-07-15)"));

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bad Deadline\",\"startDate\":\"2026-07-15\","
                                + "\"endDate\":\"2026-07-20\",\"registrationDeadline\":\"2026-07-16\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "registrationDeadline (2026-07-16) must be on or before startDate (2026-07-15)"));
    }

    /**
     * #464: PATCH /api/events/{id} — when EventService.updateEvent throws
     * IllegalArgumentException (e.g. because merged-state ordering is violated),
     * the controller must map it to HTTP 400 via GlobalExceptionHandler. This
     * test pins the HTTP mapping only; the service-side merge-and-validate path
     * is covered by EventServiceTest.validateEventDates_* unit tests.
     */
    @Test
    void updateEvent_returns400_whenServiceThrowsIllegalArgumentException() throws Exception {
        when(eventService.updateEvent(eq(5L), any()))
                .thenThrow(new IllegalArgumentException(
                        "startDate (2026-08-10) must be on or before endDate (2026-07-30)"));

        mockMvc.perform(put("/api/events/5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startDate\":\"2026-08-10\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "startDate (2026-08-10) must be on or before endDate (2026-07-30)"));
    }

    /**
     * #464: happy-path regression pin — POST /api/events with valid dates returns 201.
     */
    @Test
    void createEvent_returns201_onValidDates() throws Exception {
        EventDTO created = EventDTO.builder().id(99L).name("Summer Classic")
                .startDate("2026-07-15").endDate("2026-07-16").build();
        when(eventService.createEvent(any())).thenReturn(created);

        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Summer Classic\",\"startDate\":\"2026-07-15\","
                                + "\"endDate\":\"2026-07-16\",\"registrationDeadline\":\"2026-07-10\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(99))
                .andExpect(jsonPath("$.name").value("Summer Classic"));
    }

    // ─── #474: DTO validation — negative-path tests ───

    /**
     * #474: POST /api/events with empty body must return 400 (missing required @NotBlank fields).
     */
    @Test
    void createEvent_returns400_onEmptyBody() throws Exception {
        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events/{id}/packages with empty body must return 400.
     */
    @Test
    void addPackage_returns400_onEmptyBody() throws Exception {
        mockMvc.perform(post("/api/events/1/packages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events/{id}/fields with empty body must return 400.
     */
    @Test
    void addField_returns400_onEmptyBody() throws Exception {
        mockMvc.perform(post("/api/events/1/fields")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events/{id}/divisions with empty body must return 400.
     */
    @Test
    void addDivision_returns400_onEmptyBody() throws Exception {
        mockMvc.perform(post("/api/events/1/divisions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events/{id}/packages with invalid scope must return 400.
     */
    @Test
    void addPackage_returns400_onInvalidScope() throws Exception {
        mockMvc.perform(post("/api/events/1/packages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Gold\",\"price\":100,\"scope\":\"INVALID\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events/{id}/fields with invalid surfaceType must return 400.
     */
    @Test
    void addField_returns400_onInvalidSurfaceType() throws Exception {
        mockMvc.perform(post("/api/events/1/fields")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Field A\",\"surfaceType\":\"DIRT\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events with invalid status must return 400.
     */
    @Test
    void createEvent_returns400_onInvalidStatus() throws Exception {
        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"startDate\":\"2026-07-15\","
                                + "\"endDate\":\"2026-07-16\",\"status\":\"BOGUS\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * #474: POST /api/events with invalid eventType must return 400.
     */
    @Test
    void createEvent_returns400_onInvalidEventType() throws Exception {
        mockMvc.perform(post("/api/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test\",\"startDate\":\"2026-07-15\","
                                + "\"endDate\":\"2026-07-16\",\"eventType\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest());
    }
}
