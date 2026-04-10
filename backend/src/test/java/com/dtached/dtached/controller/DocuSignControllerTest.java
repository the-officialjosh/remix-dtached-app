package com.dtached.dtached.controller;

import com.dtached.dtached.model.Player;
import com.dtached.dtached.model.User;
import com.dtached.dtached.repository.PlayerRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.DocuSignService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class DocuSignControllerTest {

    private MockMvc mockMvc;

    @Mock private DocuSignService docuSignService;
    @Mock private UserRepository userRepository;
    @Mock private PlayerRepository playerRepository;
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

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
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

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));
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
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid DocuSign webhook signature"));
    }

    @Test
    void status_shouldReturnWaiverStatus() throws Exception {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(1L).user(user).waiverStatus("PENDING").build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        mockMvc.perform(get("/api/docusign/status")
                        .principal(new UsernamePasswordAuthenticationToken("player@test.com", null, List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waiverStatus").value("PENDING"));
    }

    @Test
    void status_shouldReturn500WhenNoPlayerProfile() throws Exception {
        User user = User.builder().id(1L).email("player@test.com").build();

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/docusign/status")
                        .principal(new UsernamePasswordAuthenticationToken("player@test.com", null, List.of())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("No player profile found"));
    }
}
