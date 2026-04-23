package com.dtached.auth.api.controller;

import com.dtached.auth.application.service.TotpService;
import com.dtached.config.GlobalExceptionHandler;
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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Verifies the /verify endpoint's DTO contract. Validation is enforced by
 * Jakarta Bean Validation on {@code TotpVerifyRequest}; invalid payloads
 * are rejected with 400 by {@link GlobalExceptionHandler} before the
 * service is touched.
 */
@ExtendWith(MockitoExtension.class)
class TotpControllerTest {

    private MockMvc mockMvc;

    @Mock private TotpService totpService;
    @InjectMocks private TotpController totpController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(totpController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("test@test.com", null, List.of())
        );
    }

    @Test
    void verify_shouldReturnSuccessWhenCodeValid() throws Exception {
        when(totpService.verifyAndEnable("test@test.com", "123456")).thenReturn(true);

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}")
                        .principal(SecurityContextHolder.getContext().getAuthentication()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(totpService).verifyAndEnable("test@test.com", "123456");
    }

    @Test
    void verify_shouldReturnBadRequestWhenCodeWrongLength() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"12345\"}")
                        .principal(SecurityContextHolder.getContext().getAuthentication()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(totpService);
    }

    @Test
    void verify_shouldReturnBadRequestWhenCodeMissing() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .principal(SecurityContextHolder.getContext().getAuthentication()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(totpService);
    }

    @Test
    void verify_shouldReturnBadRequestWhenCodeNotNumeric() throws Exception {
        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"abcdef\"}")
                        .principal(SecurityContextHolder.getContext().getAuthentication()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(totpService);
    }

    @Test
    void verify_shouldReturnBadRequestWhenServiceRejectsCode() throws Exception {
        when(totpService.verifyAndEnable("test@test.com", "000000")).thenReturn(false);

        mockMvc.perform(post("/api/auth/2fa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"000000\"}")
                        .principal(SecurityContextHolder.getContext().getAuthentication()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verify(totpService).verifyAndEnable("test@test.com", "000000");
    }
}
