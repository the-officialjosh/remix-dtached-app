package com.dtached.dtached.controller;

import com.dtached.dtached.config.SecurityConfig;
import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.security.CustomUserDetailsService;
import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.JwtService;
import com.dtached.dtached.service.AuthService;
import com.dtached.dtached.service.TotpService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests the 2FA authenticate endpoint on AuthController.
 * This endpoint is PUBLIC (no auth required) — user sends email + TOTP code
 * and gets back a JWT if valid.
 */
@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthController2faTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AuthService authService;
    @MockitoBean private TotpService totpService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private JwtAuthFilter jwtAuthFilter;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    // ─── POST /api/auth/2fa/authenticate ───

    @Test
    void authenticate2fa_shouldReturnJwtOnValidCode() throws Exception {
        when(totpService.verifyLoginCode("user@test.com", "123456")).thenReturn(true);
        when(authService.verify2faLogin("user@test.com", "123456"))
                .thenReturn(AuthResponse.builder()
                        .token("jwt-2fa")
                        .email("user@test.com")
                        .role("PLAYER")
                        .build());

        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"user@test.com\", \"code\": \"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-2fa"))
                .andExpect(jsonPath("$.email").value("user@test.com"));
    }

    @Test
    void authenticate2fa_shouldRejectInvalidCode() throws Exception {
        when(totpService.verifyLoginCode("user@test.com", "000000")).thenReturn(false);

        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"user@test.com\", \"code\": \"000000\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticate2fa_shouldRejectMissingEmail() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"123456\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate2fa_shouldRejectMissingCode() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"user@test.com\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate2fa_shouldRejectShortCode() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"user@test.com\", \"code\": \"123\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate2fa_shouldRejectLongCode() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"user@test.com\", \"code\": \"12345678\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate2fa_shouldRejectEmptyBody() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate2fa_shouldBeAccessibleWithoutAuth() throws Exception {
        // This endpoint must be public — no JWT required (user is mid-login)
        when(totpService.verifyLoginCode(anyString(), anyString())).thenReturn(false);

        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"user@test.com\", \"code\": \"999999\"}"))
                .andExpect(status().isUnauthorized()); // 401 from bad creds, NOT 403 (proves it's public)
    }
}
