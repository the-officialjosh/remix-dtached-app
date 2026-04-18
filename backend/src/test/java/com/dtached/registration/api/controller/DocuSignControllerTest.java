package com.dtached.registration.api.controller;

import com.dtached.player.domain.entity.Player;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.application.service.DocuSignService;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DocuSignControllerTest {

    private MockMvc mockMvc;

    @Mock private DocuSignService docuSignService;
    @InjectMocks private DocuSignController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void sign_shouldReturn200WithSigningUrl() throws Exception {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).firstName("Test").lastName("Player")
                .waiverStatus("PENDING").build();

        when(docuSignService.getPlayerByEmail("player@test.com")).thenReturn(player);
        when(docuSignService.createEnvelopeAndGetSigningUrl(eq(player), anyString()))
                .thenReturn("https://demo.docusign.net/signing/xyz");

        mockMvc.perform(post("/api/docusign/sign")
                        .principal(new UsernamePasswordAuthenticationToken("player@test.com", null, List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.signingUrl").value("https://demo.docusign.net/signing/xyz"));
    }

    @Test
    void sign_shouldReturn500WhenNotConfigured() throws Exception {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).firstName("Test").lastName("Player").build();

        when(docuSignService.getPlayerByEmail("player@test.com")).thenReturn(player);
        when(docuSignService.createEnvelopeAndGetSigningUrl(eq(player), anyString()))
                .thenThrow(new IllegalStateException("DocuSign is not configured"));

        mockMvc.perform(post("/api/docusign/sign")
                        .principal(new UsernamePasswordAuthenticationToken("player@test.com", null, List.of())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("DocuSign is not configured"));
    }

    @Test
    void webhook_shouldReturn200OnValidPayload() throws Exception {
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"abc\",\"envelopeSummary\":{\"status\":\"completed\"}}}";

        mockMvc.perform(post("/api/docusign/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload)
                        .header("X-DocuSign-Signature-1", "valid-hmac"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"));

        verify(docuSignService).handleWebhook(payload, "valid-hmac");
    }

    @Test
    void webhook_shouldReturn400OnInvalidHmac() throws Exception {
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"abc\",\"envelopeSummary\":{\"status\":\"completed\"}}}";
        doThrow(new RuntimeException("Invalid DocuSign webhook signature"))
                .when(docuSignService).handleWebhook(payload, "bad-hmac");

        mockMvc.perform(post("/api/docusign/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload)
                        .header("X-DocuSign-Signature-1", "bad-hmac"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Invalid signature"));
    }

    @Test
    void status_shouldReturnWaiverStatus() throws Exception {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).waiverStatus("PENDING").build();

        when(docuSignService.getPlayerByEmail("player@test.com")).thenReturn(player);

        mockMvc.perform(get("/api/docusign/status")
                        .principal(new UsernamePasswordAuthenticationToken("player@test.com", null, List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waiverStatus").value("PENDING"));
    }

    @Test
    void status_shouldReturn500WhenNoPlayerProfile() throws Exception {
        when(docuSignService.getPlayerByEmail("player@test.com"))
                .thenThrow(new RuntimeException("No player profile found"));

        mockMvc.perform(get("/api/docusign/status")
                        .principal(new UsernamePasswordAuthenticationToken("player@test.com", null, List.of())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("No player profile found"));
    }
}
