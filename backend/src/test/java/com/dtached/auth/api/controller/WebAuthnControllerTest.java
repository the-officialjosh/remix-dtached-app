package com.dtached.auth.api.controller;

import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.AuthResultHttpMapper;
import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.config.GlobalExceptionHandler;
import com.dtached.auth.application.service.WebAuthnService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.dtached.auth.api.controller.WebAuthnController;

/**
 * Locks the HTTP contract for the WebAuthn login-finish endpoint (tracks #360).
 *
 * <p>The unit tests in {@code WebAuthnServiceTest} only prove the service
 * <em>throws</em> {@link ResponseStatusException} with the right status — they
 * cannot prove the status actually leaves the app. Unless
 * {@link GlobalExceptionHandler#handleResponseStatus} catches
 * {@code ResponseStatusException} before the generic
 * {@code @ExceptionHandler(RuntimeException.class)} matches, every 4xx/5xx the
 * service intends silently becomes 500. This class is the regression guard.
 *
 * <p>Uses the unauthenticated {@code /login/finish} path so the test can run
 * under {@code MockMvcBuilders.standaloneSetup} without a full Spring Security
 * context.
 */
@ExtendWith(MockitoExtension.class)
class WebAuthnControllerTest {

    private MockMvc mockMvc;

    @Mock private WebAuthnService webAuthnService;
    @Mock private AuthenticationFacade authenticationFacade;
    @Mock private AuthResultHttpMapper responseMapper;
    @InjectMocks private WebAuthnController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void loginFinish_missingChallengeId_returns400() throws Exception {
        String body = "{\"responseJson\":\"{}\"}";

        mockMvc.perform(post("/api/auth/passkey/login/finish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginFinish_blankResponseJson_returns400() throws Exception {
        String body = "{\"challengeId\":\"abc\",\"responseJson\":\"\"}";

        mockMvc.perform(post("/api/auth/passkey/login/finish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginFinish_serviceThrowsBadRequest_returnsActual400NotGeneric500() throws Exception {
        // Stubbing the facade to surface a ResponseStatusException simulates an
        // in-service 4xx (e.g. from WebAuthnValidator upstream). Without
        // GlobalExceptionHandler.handleResponseStatus, this would be swallowed
        // by @ExceptionHandler(RuntimeException.class) and return 500.
        when(authenticationFacade.authenticate(any()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Malformed assertion"));

        String body = "{\"challengeId\":\"abc\",\"responseJson\":\"{}\"}";

        mockMvc.perform(post("/api/auth/passkey/login/finish")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
