package com.dtached.auth.api.controller;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.AuthResultHttpMapper;
import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.api.response.AuthResponse;
import com.dtached.auth.api.request.LoginRequest;
import com.dtached.auth.api.request.RegisterRequest;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.auth.application.service.AuthService;
import com.dtached.auth.application.service.LoginTrackingService;
import com.dtached.auth.application.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.dtached.auth.api.controller.AuthController;

// NOTE: unauthenticated-access enforcement for protected endpoints (e.g. /link-oauth)
// is verified via SecurityConfigTest or equivalent Spring Security integration tests.
// standaloneSetup does not wire @PreAuthorize, so those checks belong there, not here.
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("test@test.com", null, List.of());

    @Mock private AuthService authService;
    @Mock private UserService userService;
    @Mock private AuthenticationFacade authenticationFacade;
    @Mock private LoginTrackingService loginTrackingService;
    @Mock private UserRepository userRepository;
    @InjectMocks private AuthController authController;

    // Use the real mapper — it's a simple sealed-switch translator, no injected state.
    private final AuthResultHttpMapper responseMapper = new AuthResultHttpMapper();

    @BeforeEach
    void setUp() {
        // @InjectMocks cannot pick a concrete instance; inject via the constructor-style setter.
        java.lang.reflect.Field mapperField;
        try {
            mapperField = AuthController.class.getDeclaredField("responseMapper");
            mapperField.setAccessible(true);
            mapperField.set(authController, responseMapper);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
    }

    private AuthResult.Authenticated authenticated(String token) {
        AuthResponse response = AuthResponse.builder()
                .token(token).email("test@test.com").role("PLAYER").build();
        return new AuthResult.Authenticated(
                1L, token, "refresh", Instant.now().plusSeconds(3600),
                AuthMethod.PASSWORD, response);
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
    void login_shouldDelegateToFacade() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("test@test.com");
        req.setPassword("password123");

        when(authenticationFacade.authenticate(any())).thenReturn(authenticated("jwt-token"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"));

        ArgumentCaptor<PasswordCredential> captor = ArgumentCaptor.forClass(PasswordCredential.class);
        verify(authenticationFacade).authenticate(captor.capture());
        PasswordCredential sent = captor.getValue();
        assert sent.email().equals("test@test.com");
        assert sent.password().equals("password123");
        assert sent.context() != null;
    }

    @Test
    void authenticate2fa_shouldDelegateToFacadeWithPendingAuthToken() throws Exception {
        when(authenticationFacade.authenticate(any())).thenReturn(authenticated("jwt-2fa"));

        mockMvc.perform(post("/api/auth/2fa/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pendingAuthToken\":\"pending-tok\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-2fa"));

        ArgumentCaptor<TotpStepUpCredential> captor = ArgumentCaptor.forClass(TotpStepUpCredential.class);
        verify(authenticationFacade).authenticate(captor.capture());
        assert captor.getValue().pendingAuthToken().equals("pending-tok");
        assert captor.getValue().code().equals("123456");
    }

    @Test
    void googleLogin_shouldDelegateToFacade() throws Exception {
        when(authenticationFacade.authenticate(any())).thenReturn(authenticated("jwt-google"));

        mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"g-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-google"));

        ArgumentCaptor<OAuthCredential> captor = ArgumentCaptor.forClass(OAuthCredential.class);
        verify(authenticationFacade).authenticate(captor.capture());
        assert captor.getValue().idToken().equals("g-token");
    }

    @Test
    void googleLogin_shouldReturn400WhenMissingToken() throws Exception {
        mockMvc.perform(post("/api/auth/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationFacade);
    }

    @Test
    void appleLogin_shouldDelegateToFacadeWithProviderAndNames() throws Exception {
        when(authenticationFacade.authenticate(any())).thenReturn(authenticated("jwt-apple"));

        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"code-123\",\"firstName\":\"Josh\",\"lastName\":\"O\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-apple"));

        ArgumentCaptor<OAuthCredential> captor = ArgumentCaptor.forClass(OAuthCredential.class);
        verify(authenticationFacade).authenticate(captor.capture());
        OAuthCredential cred = captor.getValue();
        assert cred.provider() == OAuthProvider.APPLE;
        assert cred.idToken().equals("code-123");
        assert "Josh".equals(cred.firstName());
        assert "O".equals(cred.lastName());
    }

    @Test
    void appleLogin_shouldReturn400WhenMissingToken() throws Exception {
        mockMvc.perform(post("/api/auth/oauth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationFacade);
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
    void refreshToken_shouldDelegateToFacade() throws Exception {
        when(authenticationFacade.refresh(eq("old-refresh"), any(AuthContext.class)))
                .thenReturn(authenticated("new-jwt"));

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

        verifyNoInteractions(authenticationFacade);
    }

    @Test
    void logout_shouldDelegateToFacade() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"rt\"}"))
                .andExpect(status().isOk());

        verify(authenticationFacade).logout(eq("rt"), any(AuthContext.class));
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

    // ─── POST /api/auth/link-oauth ────────────────────────────────────────────

    @Test
    void linkOAuth_authenticatedHappyPath_returns200() throws Exception {
        User currentUser = User.builder().id(1L).email("test@test.com").role(UserRole.PLAYER).build();
        when(userService.findByEmail("test@test.com")).thenReturn(currentUser);
        when(authenticationFacade.linkOAuth(eq(currentUser), eq("g-id-tok"),
                eq(OAuthProvider.GOOGLE), isNull(), isNull()))
                .thenReturn(authenticated("linked-jwt"));

        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"g-id-tok\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("linked-jwt"));

        verify(authenticationFacade).linkOAuth(currentUser, "g-id-tok",
                OAuthProvider.GOOGLE, null, null);
    }

    @Test
    void linkOAuth_missingIdToken_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authenticationFacade);
    }

    @Test
    void linkOAuth_emailMismatch_returns400() throws Exception {
        User currentUser = User.builder().id(1L).email("test@test.com").role(UserRole.PLAYER).build();
        when(userService.findByEmail("test@test.com")).thenReturn(currentUser);
        when(authenticationFacade.linkOAuth(eq(currentUser), anyString(),
                any(OAuthProvider.class), any(), any()))
                .thenReturn(new AuthResult.Failed(
                        AuthFailureReason.OAUTH_LINK_EMAIL_MISMATCH,
                        "auth.oauth.link.email-mismatch"));

        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"mismatch-tok\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("OAUTH_LINK_EMAIL_MISMATCH"));
    }

    @Test
    void linkOAuth_subjectConflict_returns409() throws Exception {
        User currentUser = User.builder().id(1L).email("test@test.com").role(UserRole.PLAYER).build();
        when(userService.findByEmail("test@test.com")).thenReturn(currentUser);
        when(authenticationFacade.linkOAuth(eq(currentUser), anyString(),
                any(OAuthProvider.class), any(), any()))
                .thenReturn(new AuthResult.Failed(
                        AuthFailureReason.OAUTH_LINK_SUBJECT_CONFLICT,
                        "auth.oauth.link.already-linked-elsewhere"));

        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"conflict-tok\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("OAUTH_LINK_SUBJECT_CONFLICT"));
    }

    @Test
    @org.junit.jupiter.api.DisplayName("#574 T7 — POST /auth/link-oauth with GOOGLE when user has APPLE linked → 409")
    void linkOAuth_anotherProviderBound_returns409() throws Exception {
        User currentUser = User.builder().id(1L).email("test@test.com").role(UserRole.PLAYER).build();
        when(userService.findByEmail("test@test.com")).thenReturn(currentUser);
        when(authenticationFacade.linkOAuth(eq(currentUser), anyString(),
                any(OAuthProvider.class), any(), any()))
                .thenReturn(new AuthResult.Failed(
                        AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND,
                        "auth.oauth.link.another-provider-bound"));

        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"apple-tok\",\"provider\":\"GOOGLE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("OAUTH_LINK_ANOTHER_PROVIDER_BOUND"));
    }

    @Test
    @org.junit.jupiter.api.DisplayName("#574 — POST /auth/link-oauth with provider=APPLE routes to Apple")
    void linkOAuth_appleProvider_routesToApple() throws Exception {
        User currentUser = User.builder().id(1L).email("test@test.com").role(UserRole.PLAYER).build();
        when(userService.findByEmail("test@test.com")).thenReturn(currentUser);
        when(authenticationFacade.linkOAuth(eq(currentUser), anyString(),
                eq(OAuthProvider.APPLE), eq("Josh"), eq("O")))
                .thenReturn(authenticated("apple-linked-jwt"));

        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"apple-code\",\"provider\":\"APPLE\","
                                + "\"firstName\":\"Josh\",\"lastName\":\"O\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("apple-linked-jwt"));

        ArgumentCaptor<OAuthProvider> providerCaptor = ArgumentCaptor.forClass(OAuthProvider.class);
        verify(authenticationFacade).linkOAuth(eq(currentUser), eq("apple-code"),
                providerCaptor.capture(), eq("Josh"), eq("O"));
        assertEquals(OAuthProvider.APPLE, providerCaptor.getValue(), "provider must be APPLE");
    }

    @Test
    @org.junit.jupiter.api.DisplayName("#574 — POST /auth/link-oauth without provider defaults to GOOGLE (backward compat)")
    void linkOAuth_missingProvider_defaultsToGoogle() throws Exception {
        User currentUser = User.builder().id(1L).email("test@test.com").role(UserRole.PLAYER).build();
        when(userService.findByEmail("test@test.com")).thenReturn(currentUser);
        when(authenticationFacade.linkOAuth(eq(currentUser), anyString(),
                eq(OAuthProvider.GOOGLE), isNull(), isNull()))
                .thenReturn(authenticated("google-linked-jwt"));

        mockMvc.perform(post("/api/auth/link-oauth")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\":\"g-tok\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<OAuthProvider> providerCaptor = ArgumentCaptor.forClass(OAuthProvider.class);
        verify(authenticationFacade).linkOAuth(eq(currentUser), eq("g-tok"),
                providerCaptor.capture(), isNull(), isNull());
        assertEquals(OAuthProvider.GOOGLE, providerCaptor.getValue(),
                "omitted provider must default to GOOGLE for backward compat");
    }
}
