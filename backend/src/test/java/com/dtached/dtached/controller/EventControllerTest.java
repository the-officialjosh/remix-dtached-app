package com.dtached.dtached.controller;

import com.dtached.dtached.dto.EventDTO;
import com.dtached.dtached.dto.EventPackageDTO;
import com.dtached.dtached.dto.EventRegistrationDTO;
import com.dtached.dtached.service.EventRegistrationService;
import com.dtached.dtached.service.EventService;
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
    @Mock private EventRegistrationService eventRegistrationService;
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
        EventRegistrationDTO reg = EventRegistrationDTO.builder().id(1L).status("REGISTERED").build();
        when(eventRegistrationService.registerTeam(eq(1L), eq("coach@test.com"), any())).thenReturn(reg);

        mockMvc.perform(post("/api/events/1/register")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packageId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REGISTERED"));
    }

    @Test
    void registerTeam_shouldReturn400OnError() throws Exception {
        when(eventRegistrationService.registerTeam(eq(1L), eq("coach@test.com"), any())).thenThrow(new RuntimeException("Already registered"));

        mockMvc.perform(post("/api/events/1/register")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packageId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Already registered"));
    }

    @Test
    void getMyRegistrations_shouldReturn200() throws Exception {
        when(eventRegistrationService.getMyRegistrations("coach@test.com")).thenReturn(List.of());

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
