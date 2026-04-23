package com.dtached.admin.api.controller;

import com.dtached.admin.application.service.AdminEmailService;
import com.dtached.config.GlobalExceptionHandler;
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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Verifies DTO validation on the admin-email mutation endpoints.
 * The three endpoints each reject malformed payloads with 400 before
 * the service is touched.
 */
@ExtendWith(MockitoExtension.class)
class AdminEmailControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken("admin@test.com", null, List.of());

    @Mock private AdminEmailService adminEmailService;
    @InjectMocks private AdminEmailController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void sendBulkEmail_shouldReturn200OnValidPayload() throws Exception {
        when(adminEmailService.resolveAdminId("admin@test.com")).thenReturn(1L);
        when(adminEmailService.sendBulkEmail("WELCOME", 1L)).thenReturn(Map.of("sent", 10));

        mockMvc.perform(post("/api/admin/email/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WELCOME\"}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isOk());

        verify(adminEmailService).sendBulkEmail("WELCOME", 1L);
    }

    @Test
    void sendBulkEmail_shouldReturn400WhenTypeMissing() throws Exception {
        mockMvc.perform(post("/api/admin/email/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminEmailService);
    }

    @Test
    void sendCustomEmail_shouldReturn400WhenSubjectMissing() throws Exception {
        mockMvc.perform(post("/api/admin/email/custom")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"Hello\"}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminEmailService);
    }

    @Test
    void sendIndividualEmail_shouldReturn400WhenUserIdMissing() throws Exception {
        mockMvc.perform(post("/api/admin/email/individual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Hello\",\"body\":\"World\"}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminEmailService);
    }

    @Test
    void sendIndividualEmail_shouldReturn400WhenUserIdNotPositive() throws Exception {
        mockMvc.perform(post("/api/admin/email/individual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":-5,\"subject\":\"Hello\",\"body\":\"World\"}")
                        .principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(adminEmailService);
    }
}
