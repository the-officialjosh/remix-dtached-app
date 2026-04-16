package com.dtached.controller;

import com.dtached.dto.AdminUserDetailDTO;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.UserRepository;
import com.dtached.auth.spring.jwt.DtachedJwtEncoder;
import com.dtached.service.AdminService;
import com.dtached.service.AuditService;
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
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AdminUserControllerTest {

    private MockMvc mockMvc;
    private static final UsernamePasswordAuthenticationToken ADMIN_AUTH =
            new UsernamePasswordAuthenticationToken("admin@test.com", null, List.of());

    @Mock private AdminService adminService;
    @Mock private UserRepository userRepository;
    @Mock private DtachedJwtEncoder jwtEncoder;
    @Mock private AuditService auditService;
    @InjectMocks private AdminUserController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        ReflectionTestUtils.setField(controller, "impersonationExpirationMs", 1800000L);
    }

    @Test
    void getUserDetail_shouldReturn200() throws Exception {
        AdminUserDetailDTO dto = AdminUserDetailDTO.builder()
                .id(1L).email("test@test.com").firstName("John").lastName("Doe")
                .role("PLAYER").isActive(true).build();
        when(adminService.getUserDetail(1L)).thenReturn(dto);

        mockMvc.perform(get("/api/admin/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@test.com"))
                .andExpect(jsonPath("$.firstName").value("John"));
    }

    @Test
    void activateUser_shouldReturn200() throws Exception {
        User user = User.builder().id(1L).isActive(false).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        mockMvc.perform(put("/api/admin/users/1/activate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User activated"));

        verify(userRepository).save(user);
    }

    @Test
    void deactivateUser_shouldReturn200() throws Exception {
        User user = User.builder().id(1L).isActive(true).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        mockMvc.perform(put("/api/admin/users/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User deactivated"));
    }

    @Test
    void deleteUser_shouldReturn200() throws Exception {
        mockMvc.perform(delete("/api/admin/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User deleted"));

        verify(adminService).deleteUser(1L);
    }

    @Test
    void changeUserRole_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"COACH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Role updated to COACH"));

        verify(adminService).changeUserRole(1L, UserRole.COACH);
    }

    @Test
    void changeUserRole_shouldReturn400ForInvalidRole() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"INVALID\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid role: INVALID"));
    }

    @Test
    void changeUserRole_shouldReturn400WhenMissing() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Role is required"));
    }

    @Test
    void resetPassword_shouldReturn200() throws Exception {
        mockMvc.perform(put("/api/admin/users/1/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tempPassword\":\"Temp1234!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").exists());

        verify(adminService).adminResetUserPassword(1L, "Temp1234!");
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
        when(userRepository.findById(5L)).thenReturn(Optional.of(target));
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
        when(userRepository.findById(5L)).thenReturn(Optional.of(target));

        mockMvc.perform(post("/api/admin/users/5/impersonate").principal(ADMIN_AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Cannot impersonate another admin"));
    }
}
