package com.dtached.dtached.controller;

import com.dtached.dtached.config.SecurityConfig;
import com.dtached.dtached.security.CustomUserDetailsService;
import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.JwtService;
import com.dtached.dtached.service.TotpService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TotpController.class)
@Import(SecurityConfig.class)
class TotpControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private TotpService totpService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private JwtAuthFilter jwtAuthFilter;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    // ─── POST /api/auth/2fa/setup ───

    @Test
    @WithMockUser(username = "user@test.com")
    void setup_shouldReturnSecretAndQrCode() throws Exception {
        when(totpService.generateSecret("user@test.com"))
                .thenReturn(new TotpService.TotpSetupResponse("SECRET123", "data:image/png;base64,qr"));

        mockMvc.perform(post("/api/auth/2fa/setup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret").value("SECRET123"))
                .andExpect(jsonPath("$.qrCode").value("data:image/png;base64,qr"));
    }

    @Test
    void setup_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/setup"))
                .andExpect(status().isUnauthorized());
    }

    // ─── POST /api/auth/2fa/verify ───

    @Test
    @WithMockUser(username = "user@test.com")
    void verify_shouldReturn200OnValidCode() throws Exception {
        when(totpService.verifyAndEnable("user@test.com", "123456")).thenReturn(true);

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @WithMockUser(username = "user@test.com")
    void verify_shouldReturn400OnInvalidCode() throws Exception {
        when(totpService.verifyAndEnable("user@test.com", "999999")).thenReturn(false);

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"999999\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @WithMockUser(username = "user@test.com")
    void verify_shouldReturn400ForShortCode() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @WithMockUser(username = "user@test.com")
    void verify_shouldReturn400ForMissingCode() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ─── DELETE /api/auth/2fa ───

    @Test
    @WithMockUser(username = "user@test.com")
    void disable_shouldReturn200() throws Exception {
        doNothing().when(totpService).disable("user@test.com");

        mockMvc.perform(delete("/api/auth/2fa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void disable_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(delete("/api/auth/2fa"))
                .andExpect(status().isUnauthorized());
    }

    // ─── GET /api/auth/2fa/status ───

    @Test
    @WithMockUser(username = "user@test.com")
    void status_shouldReturnEnabledTrue() throws Exception {
        when(totpService.is2faEnabled("user@test.com")).thenReturn(true);

        mockMvc.perform(get("/api/auth/2fa/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    @WithMockUser(username = "user@test.com")
    void status_shouldReturnFalse() throws Exception {
        when(totpService.is2faEnabled("user@test.com")).thenReturn(false);

        mockMvc.perform(get("/api/auth/2fa/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
    }
}
