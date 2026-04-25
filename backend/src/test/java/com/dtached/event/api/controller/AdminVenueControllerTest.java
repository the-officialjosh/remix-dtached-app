package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.VenueResponse;
import com.dtached.event.application.service.VenueService;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Standalone-MockMvc tests for {@link AdminVenueController}. Method-level
 * security ({@code @PreAuthorize}) is not exercised here — that's covered
 * by the project's integration test setup; what we validate is the happy
 * path and request validation (400 on blank name).
 */
@ExtendWith(MockitoExtension.class)
class AdminVenueControllerTest {

    private MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();

    @Mock VenueService venueService;
    @InjectMocks AdminVenueController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void list_returnsVenues() throws Exception {
        when(venueService.listAll()).thenReturn(List.of(
                new VenueResponse(1L, "Park", "123 Main", 500,
                        Map.of("parking", true), 3L,
                        LocalDateTime.now(), LocalDateTime.now())));

        mvc.perform(get("/api/admin/venues"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].fieldCount").value(3));
    }

    @Test
    void create_withBlankName_returns400() throws Exception {
        String body = json.writeValueAsString(Map.of("name", "", "location", "x"));
        mvc.perform(post("/api/admin/venues")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withValidPayload_returns201() throws Exception {
        when(venueService.create(any())).thenReturn(new VenueResponse(
                10L, "New", "Loc", 100, null, 0L,
                LocalDateTime.now(), LocalDateTime.now()));

        String body = json.writeValueAsString(Map.of(
                "name", "New", "location", "Loc", "capacity", 100));

        mvc.perform(post("/api/admin/venues")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    void create_withNegativeCapacity_returns400() throws Exception {
        String body = json.writeValueAsString(Map.of(
                "name", "X", "location", "Y", "capacity", -1));
        mvc.perform(post("/api/admin/venues")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
