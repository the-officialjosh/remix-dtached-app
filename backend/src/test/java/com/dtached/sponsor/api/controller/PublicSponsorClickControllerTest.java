package com.dtached.sponsor.api.controller;

import com.dtached.sponsor.application.service.SponsorClickService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.net.URI;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PublicSponsorClickControllerTest {

    private MockMvc mockMvc;

    @Mock private SponsorClickService clickService;
    @InjectMocks private PublicSponsorClickController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void click_returns302WithLocationOnHappyPath() throws Exception {
        when(clickService.recordClickAndResolve(eq(5L), anyString(), any()))
                .thenReturn(Optional.of(URI.create("https://acme.example/x")));

        mockMvc.perform(get("/api/public/sponsors/placements/5/click"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://acme.example/x"));
    }

    @Test
    void click_returns404WhenServiceReturnsEmpty() throws Exception {
        when(clickService.recordClickAndResolve(eq(99L), anyString(), any()))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/public/sponsors/placements/99/click"))
                .andExpect(status().isNotFound());
    }

    @Test
    void click_usesXForwardedForWhenPresent() throws Exception {
        when(clickService.recordClickAndResolve(eq(5L), eq("9.9.9.9"), any()))
                .thenReturn(Optional.of(URI.create("https://acme.example/x")));

        mockMvc.perform(get("/api/public/sponsors/placements/5/click")
                        .header("X-Forwarded-For", "9.9.9.9, 10.0.0.1")
                        .header("User-Agent", "Mozilla/5.0"))
                .andExpect(status().isFound());

        verify(clickService).recordClickAndResolve(5L, "9.9.9.9", "Mozilla/5.0");
    }
}
