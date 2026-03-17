package com.dtached.dtached.controller;

import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.dto.LoginRequest;
import com.dtached.dtached.dto.RegisterRequest;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.service.AuthService;
import com.dtached.dtached.service.LoginTrackingService;
import com.dtached.dtached.service.OAuthService;
import com.dtached.dtached.service.TotpService;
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

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("test@test.com", null, List.of());

    @Mock private AuthService authService;
    @Mock private TotpService totpService;
    @Mock private OAuthService oAuthService;
    @Mock private LoginTrackingService loginTrackingService;
    @Mock private UserRepository userRepository;
    @InjectMocks private AuthController authController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
    }

    @Test
    void register_shouldReturn201() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("test@test.com");
        req.setPassword("password123");
        req.setFirstName("John");
        req.setLastName("Doe");

        AuthResponse response = AuthResponse.builder()
                .token("jwt-token").email("test@test.com").role("PLAYER").build();
        when(authService.register(any(RegisterRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.email").value("test@test.com"));
    }

    @Test
    void login_shouldReturn200WithToken() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("test@test.com");
        req.setPassword("password123");

        AuthResponse response = AuthResponse.builder()
                .token("jwt-token").email("test@test.com").role("PLAYER").build();
        when(authService.login(any(LoginRequest.class))).thenReturn(response);
        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"));
    }

    @Test
    void forgotPassword_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@test.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        verify(authService).requestPasswordReset("test@test.com");
    }

    @Test
    void resetPassword_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"reset-token\",\"password\":\"newpass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password reset successfully"));

        verify(authService).resetPassword("reset-token", "newpass123");
    }

    @Test
    void refreshToken_shouldReturn200() throws Exception {
        AuthResponse response = AuthResponse.builder().token("new-jwt").build();
        when(authService.refreshAccessToken("old-refresh")).thenReturn(response);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"old-refresh\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("new-jwt"));
    }

    @Test
    void refreshToken_shouldReturn400WhenMissing() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getCurrentUser_shouldReturn200() throws Exception {
        AuthResponse response = AuthResponse.builder()
                .email("test@test.com").role("PLAYER").build();
        when(authService.getCurrentUser("test@test.com")).thenReturn(response);

        mockMvc.perform(get("/api/auth/me").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@test.com"));
    }

    @Test
    void confirmEmail_shouldReturn200() throws Exception {
        AuthResponse response = AuthResponse.builder().email("test@test.com").build();
        when(authService.confirmEmail("my-token")).thenReturn(response);

        mockMvc.perform(get("/api/auth/confirm").param("token", "my-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@test.com"));
    }
}
