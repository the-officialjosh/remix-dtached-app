package com.dtached.event.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.event.api.response.FieldVenueResponse;
import com.dtached.event.application.service.FieldVenueService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminFieldControllerTest {

    private MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();

    @Mock FieldVenueService fieldVenueService;
    @InjectMocks AdminFieldController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void list_byVenueId_returnsFields() throws Exception {
        when(fieldVenueService.listByVenue(5L)).thenReturn(List.of(
                new FieldVenueResponse(1L, 5L, "F1", 1, null, null, null, null,
                        100, "TURF", "AVAILABLE", null, null)));
        mvc.perform(get("/api/admin/fields").param("venueId", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].venueId").value(5));
    }

    @Test
    void list_withoutVenueIdParam_returns400() throws Exception {
        mvc.perform(get("/api/admin/fields"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bulk_returnsUpdatedFields() throws Exception {
        when(fieldVenueService.bulkUpdateCondition(any())).thenReturn(List.of(
                new FieldVenueResponse(1L, 5L, "F1", 1,
                        com.dtached.event.domain.entity.FieldCondition.FAIR,
                        18, 80, null, 100, "TURF", "AVAILABLE", null, null)));

        String body = json.writeValueAsString(Map.of(
                "fieldIds", List.of(1, 2),
                "condition", "FAIR",
                "weatherTempCelsius", 18,
                "weatherHumidityPct", 80,
                "reason", "post-rain"));

        mvc.perform(patch("/api/admin/fields/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fieldCondition").value("FAIR"));
    }

    @Test
    void bulk_withEmptyIdList_returns400() throws Exception {
        String body = json.writeValueAsString(Map.of(
                "fieldIds", List.of(), "condition", "GOOD"));
        mvc.perform(patch("/api/admin/fields/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
