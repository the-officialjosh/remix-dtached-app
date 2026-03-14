package com.dtached.dtached.controller;

import com.dtached.dtached.config.SecurityConfig;
import com.dtached.dtached.security.CustomUserDetailsService;
import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.JwtService;
import com.dtached.dtached.service.WebAuthnService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WebAuthnController.class)
@Import(SecurityConfig.class)
class WebAuthnControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private WebAuthnService webAuthnService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private JwtAuthFilter jwtAuthFilter;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    // ─── POST /api/auth/passkey/register/begin ───

    @Test
    @WithMockUser(username = "user@test.com")
    void beginRegistration_shouldReturnOptions() throws Exception {
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("challenge", "test-challenge");
        options.put("rp", Map.of("name", "Dtached", "id", "localhost"));
        options.put("timeout", 60000);
        when(webAuthnService.beginRegistration("user@test.com")).thenReturn(options);

        mockMvc.perform(post("/api/auth/passkey/register/begin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challenge").value("test-challenge"))
                .andExpect(jsonPath("$.rp.name").value("Dtached"))
                .andExpect(jsonPath("$.timeout").value(60000));
    }

    @Test
    void beginRegistration_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/auth/passkey/register/begin"))
                .andExpect(status().isUnauthorized());
    }

    // ─── POST /api/auth/passkey/register/finish ───

    @Test
    @WithMockUser(username = "user@test.com")
    void finishRegistration_shouldReturnSuccess() throws Exception {
        when(webAuthnService.finishRegistration(eq("user@test.com"), any())).thenReturn(true);

        mockMvc.perform(post("/api/auth/passkey/register/finish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": \"cred-id\", \"publicKey\": \"pk\", \"displayName\": \"My Key\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void finishRegistration_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/auth/passkey/register/finish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": \"cred-id\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ─── POST /api/auth/passkey/login/begin (public) ───

    @Test
    void beginAuthentication_shouldBePublic() throws Exception {
        Map<String, Object> options = Map.of("challenge", "auth-challenge", "rpId", "localhost");
        when(webAuthnService.beginAuthentication()).thenReturn(options);

        mockMvc.perform(post("/api/auth/passkey/login/begin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challenge").value("auth-challenge"));
    }

    // ─── POST /api/auth/passkey/login/finish (public) ───

    @Test
    void finishAuthentication_shouldReturnJwt() throws Exception {
        Map<String, Object> result = Map.of("token", "jwt-here", "email", "user@test.com", "role", "PLAYER");
        when(webAuthnService.finishAuthentication(any())).thenReturn(result);

        mockMvc.perform(post("/api/auth/passkey/login/finish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\": \"cred-id\", \"challenge\": \"xyz\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-here"))
                .andExpect(jsonPath("$.email").value("user@test.com"));
    }

    // ─── GET /api/auth/passkey/list ───

    @Test
    @WithMockUser(username = "user@test.com")
    void listCredentials_shouldReturnList() throws Exception {
        List<Map<String, Object>> creds = List.of(
                Map.of("id", 1, "displayName", "Passkey 1"),
                Map.of("id", 2, "displayName", "Passkey 2")
        );
        when(webAuthnService.listCredentials("user@test.com")).thenReturn(creds);

        mockMvc.perform(get("/api/auth/passkey/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].displayName").value("Passkey 1"));
    }

    @Test
    void listCredentials_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/auth/passkey/list"))
                .andExpect(status().isUnauthorized());
    }

    // ─── DELETE /api/auth/passkey/{credentialId} ───

    @Test
    @WithMockUser(username = "user@test.com")
    void deleteCredential_shouldReturnSuccess() throws Exception {
        doNothing().when(webAuthnService).deleteCredential("user@test.com", 42L);

        mockMvc.perform(delete("/api/auth/passkey/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void deleteCredential_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(delete("/api/auth/passkey/42"))
                .andExpect(status().isUnauthorized());
    }
}
