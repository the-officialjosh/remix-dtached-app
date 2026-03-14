package com.dtached.dtached.config;

import com.dtached.dtached.security.CustomUserDetailsService;
import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.JwtService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests the SecurityConfig route access rules.
 * Uses an empty @WebMvcTest (no specific controller) with the real SecurityConfig
 * to verify that endpoints enforce proper authentication and role-based access.
 */
@WebMvcTest
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private JwtAuthFilter jwtAuthFilter;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    // ─── Public endpoints (/api/auth/**) ───

    @Nested
    class PublicEndpoints {

        @Test
        void authLogin_shouldBePublic() throws Exception {
            mockMvc.perform(post("/api/auth/login")
                            .contentType("application/json")
                            .content("{\"email\":\"a@b.com\",\"password\":\"pw\"}"))
                    .andExpect(status().is4xxClientError()); // 4xx but NOT 401/403
        }

        @Test
        void authRegister_shouldBePublic() throws Exception {
            mockMvc.perform(post("/api/auth/register")
                            .contentType("application/json")
                            .content("{\"email\":\"a@b.com\",\"password\":\"pass1234\",\"firstName\":\"A\",\"lastName\":\"B\"}"))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        void auth2faAuthenticate_shouldBePublic() throws Exception {
            mockMvc.perform(post("/api/auth/2fa/authenticate")
                            .contentType("application/json")
                            .content("{\"email\":\"a@b.com\",\"code\":\"123456\"}"))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        void passkeyLoginBegin_shouldBePublic() throws Exception {
            mockMvc.perform(post("/api/auth/passkey/login/begin"))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        void passkeyLoginFinish_shouldBePublic() throws Exception {
            mockMvc.perform(post("/api/auth/passkey/login/finish")
                            .contentType("application/json")
                            .content("{\"id\":\"abc\"}"))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        void forgotPassword_shouldBePublic() throws Exception {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType("application/json")
                            .content("{\"email\":\"a@b.com\"}"))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        void actuatorHealth_shouldBePublic() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().is4xxClientError());
        }
    }

    // ─── Admin-only endpoints (/api/admin/**) ───

    @Nested
    class AdminEndpoints {

        @Test
        void auditLog_shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/admin/audit-log"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = {"PLAYER"})
        void auditLog_shouldRejectPlayer() throws Exception {
            mockMvc.perform(get("/api/admin/audit-log"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(roles = {"COACH"})
        void auditLog_shouldRejectCoach() throws Exception {
            mockMvc.perform(get("/api/admin/audit-log"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(roles = {"STAFF"})
        void auditLog_shouldRejectStaff() throws Exception {
            mockMvc.perform(get("/api/admin/audit-log"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(roles = {"TEAM_MANAGER"})
        void auditLog_shouldRejectTeamManager() throws Exception {
            mockMvc.perform(get("/api/admin/audit-log"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void trash_shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/admin/trash"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = {"PLAYER"})
        void restore_shouldRejectPlayer() throws Exception {
            mockMvc.perform(post("/api/admin/restore/players/1"))
                    .andExpect(status().isForbidden());
        }
    }

    // ─── Authenticated endpoints that require specific roles ───

    @Nested
    class RoleRestrictedEndpoints {

        @Test
        void changePassword_shouldRequireAuthentication() throws Exception {
            mockMvc.perform(post("/api/auth/change-password")
                            .contentType("application/json")
                            .content("{\"currentPassword\":\"old\",\"newPassword\":\"newpass123\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void forceResetPassword_shouldRequireAuthentication() throws Exception {
            mockMvc.perform(post("/api/auth/force-reset-password")
                            .contentType("application/json")
                            .content("{\"newPassword\":\"newpass123\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void freeAgents_shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/free-agents"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = {"PLAYER"})
        void freeAgents_shouldRejectPlayer() throws Exception {
            mockMvc.perform(get("/api/free-agents"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void notifications_shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/api/notifications"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = {"PLAYER"})
        void notifications_shouldAllowAuthenticated() throws Exception {
            mockMvc.perform(get("/api/notifications"))
                    .andExpect(status().is4xxClientError()); // Not 401 or 403
        }
    }

    // ─── 2FA endpoints requiring authentication ───

    @Nested
    class TwoFactorEndpoints {

        @Test
        void setup_shouldRequireAuth() throws Exception {
            mockMvc.perform(post("/api/auth/2fa/setup"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void verify_shouldRequireAuth() throws Exception {
            mockMvc.perform(post("/api/auth/2fa/verify")
                            .contentType("application/json")
                            .content("{\"code\":\"123456\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void disable_shouldRequireAuth() throws Exception {
            mockMvc.perform(delete("/api/auth/2fa"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void status_shouldRequireAuth() throws Exception {
            mockMvc.perform(get("/api/auth/2fa/status"))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ─── Passkey management endpoints ───

    @Nested
    class PasskeyEndpoints {

        @Test
        void registerBegin_shouldRequireAuth() throws Exception {
            mockMvc.perform(post("/api/auth/passkey/register/begin"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void registerFinish_shouldRequireAuth() throws Exception {
            mockMvc.perform(post("/api/auth/passkey/register/finish")
                            .contentType("application/json")
                            .content("{\"id\":\"abc\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void list_shouldRequireAuth() throws Exception {
            mockMvc.perform(get("/api/auth/passkey/list"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void delete_shouldRequireAuth() throws Exception {
            mockMvc.perform(delete("/api/auth/passkey/1"))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ─── Swagger ───

    @Nested
    class SwaggerEndpoints {

        @Test
        void swagger_shouldRejectUnauthenticated() throws Exception {
            mockMvc.perform(get("/swagger-ui/index.html"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @WithMockUser(roles = {"PLAYER"})
        void swagger_shouldRejectNonAdmin() throws Exception {
            mockMvc.perform(get("/swagger-ui/index.html"))
                    .andExpect(status().isForbidden());
        }
    }
}
