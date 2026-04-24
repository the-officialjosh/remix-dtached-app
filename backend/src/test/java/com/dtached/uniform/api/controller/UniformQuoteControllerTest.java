package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformQuoteService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class UniformQuoteControllerTest {

    private MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("admin@dtached.com", null, List.of());

    @Mock UniformQuoteService service;
    @Mock UniformRequestMapper mapper;
    @InjectMocks UniformQuoteController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void sendQuote_returns200WithDto() throws Exception {
        UniformRequest quoted = UniformRequest.builder()
                .id(7L).status(UniformRequestStatus.QUOTED).build();
        UniformRequestResponse dto = new UniformRequestResponse(
                7L, 1L, "Raiders", UniformRequestStatus.QUOTED,
                null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null,
                65000, "CAD", null, null, null, List.of(), List.of());
        when(service.sendQuote(anyLong(), anyInt(), anyString(), anyString(),
                eq("admin@dtached.com"))).thenReturn(quoted);
        when(mapper.toResponse(any())).thenReturn(dto);

        Map<String, Object> body = new HashMap<>();
        body.put("amountCents", 65000);
        body.put("currency", "CAD");
        body.put("quoteNotes", "Includes shipping");

        mvc.perform(post("/api/admin/uniform-requests/7/quote")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.status").value("QUOTED"))
                .andExpect(jsonPath("$.quoteAmountCents").value(65000));

        verify(service).sendQuote(7L, 65000, "CAD", "Includes shipping",
                "admin@dtached.com");
    }

    @Test
    void sendQuote_passesNullNotesThroughToService() throws Exception {
        UniformRequest quoted = UniformRequest.builder()
                .id(7L).status(UniformRequestStatus.QUOTED).build();
        UniformRequestResponse dto = new UniformRequestResponse(
                7L, 1L, "Raiders", UniformRequestStatus.QUOTED,
                null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null,
                65000, "CAD", null, null, null, List.of(), List.of());
        when(service.sendQuote(anyLong(), anyInt(), anyString(), any(),
                eq("admin@dtached.com"))).thenReturn(quoted);
        when(mapper.toResponse(any())).thenReturn(dto);

        mvc.perform(post("/api/admin/uniform-requests/7/quote")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountCents\":65000,\"currency\":\"CAD\"}"))
                .andExpect(status().isOk());

        // Null notes = "preserve existing" (Important #3); service receives null verbatim.
        verify(service).sendQuote(7L, 65000, "CAD", null, "admin@dtached.com");
    }
}
