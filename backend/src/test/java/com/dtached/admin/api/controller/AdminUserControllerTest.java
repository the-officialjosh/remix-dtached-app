package com.dtached.admin.api.controller;

import com.dtached.admin.api.response.AdminUserDetailDTO;
import com.dtached.admin.api.response.AdminUserDTO;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.admin.application.service.AdminUserService;
import com.dtached.audit.application.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminUserControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken("admin@test.com", null, List.of());

    @Mock private AdminUserService adminUserService;
    @Mock private DtachedJwtEncoder jwtEncoder;
    @Mock private AuditService auditService;
    @InjectMocks private AdminUserController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.dtached.config.GlobalExceptionHandler())
                .build();
        ReflectionTestUtils.setField(controller, "impersonationExpirationMs", 1800000L);
    }

    @Test
    void getUserDetail_shouldReturn200() throws Exception {
        AdminUserDetailDTO dto = AdminUserDetailDTO.builder()
                .id(1L).email("test@test.com").firstName("John").lastName("Doe")
                .role("PLAYER").isActive(true).build();
        when(adminUserService.getUserDetail(1L)).thenReturn(dto);

        mockMvc.perform(get("/api/admin/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@test.com"))
                .andExpect(jsonPath("$.firstName").value("John"));
    }

    @Test
    void activateUser_shouldReturn200() throws Exception {
        doNothing().when(adminUserService).activateUser(1L);

        mockMvc.perform(put("/api/admin/users/1/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User activated"));

        verify(adminUserService).activateUser(1L);
    }

    @Test
    void deactivateUser_shouldReturn200() throws Exception {
        doNothing().when(adminUserService).deactivateUser(1L);

        mockMvc.perform(put("/api/admin/users/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User deactivated"));
    }

    @Test
    void deleteUser_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/admin/users/1"))
                .andExpect(status().isNoContent());

        verify(adminUserService).deleteUser(1L);
    }

    @Test
    void changeUserRole_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"COACH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Role updated to COACH"));

        verify(adminUserService).changeUserRole(eq(1L), eq(UserRole.COACH), any());
    }

    @Test
    void changeUserRole_shouldReturn400ForInvalidRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"INVALID\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.role").exists());

        verifyNoInteractions(adminUserService);
    }

    @Test
    void changeUserRole_shouldReturn400WhenMissing() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.role").exists());

        verifyNoInteractions(adminUserService);
    }

    @Test
    void resetPassword_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tempPassword\":\"Temp1234!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        verify(adminUserService).adminResetUserPassword(1L, "Temp1234!");
    }

    @Test
    void resetPassword_shouldReturn400WhenEmpty() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tempPassword\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void impersonateUser_shouldReturn200() throws Exception {
        User target = User.builder().id(5L).email("player@test.com")
                .role(UserRole.PLAYER).firstName("Jane").lastName("Doe")
                .tokenVersion(0).build();
        when(adminUserService.findUserForImpersonation(5L)).thenReturn(target);
        when(jwtEncoder.issueImpersonationToken(target, "admin@test.com"))
                .thenReturn("impersonation-jwt");

        mockMvc.perform(post("/api/admin/users/5/impersonate").principal(ADMIN_AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("impersonation-jwt"))
                .andExpect(jsonPath("$.email").value("player@test.com"));

        verify(jwtEncoder).issueImpersonationToken(target, "admin@test.com");
        verify(jwtEncoder, never()).issueAccessToken(any());
    }

    @Test
    void impersonateUser_shouldRejectAdminTarget() throws Exception {
        User target = User.builder().id(5L).email("other-admin@test.com")
                .role(UserRole.ADMIN).build();
        when(adminUserService.findUserForImpersonation(5L)).thenReturn(target);

        mockMvc.perform(post("/api/admin/users/5/impersonate").principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot impersonate another admin"));
    }
}
