package com.dtached.audit.api.controller;

import com.dtached.config.GlobalExceptionHandler;
import com.dtached.audit.api.response.AuditLogDTO;
import com.dtached.audit.infrastructure.mapper.AuditLogMapper;
import com.dtached.auth.domain.entity.User;
import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuditControllerTest {

    private MockMvc mockMvc;

    private static final String ADMIN_EMAIL = "admin@dtached.com";
    private static final Long ADMIN_ID = 42L;
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken(ADMIN_EMAIL, null, List.of());

    @Mock private AuditService auditService;
    @Mock private AuditLogMapper auditLogMapper;
    @Mock private UserService userService;
    @InjectMocks private AuditController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ── POST /restore/{entityType}/{entityId} ──

    @Test
    void restore_shouldReturn200WithSuccessDTO_whenEntityExists() throws Exception {
        User adminUser = new User();
        adminUser.setId(ADMIN_ID);

        when(userService.findByEmail(ADMIN_EMAIL)).thenReturn(adminUser);
        when(auditService.restore("players", 10L, ADMIN_ID)).thenReturn(true);

        mockMvc.perform(post("/api/admin/restore/players/10").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Entity restored"));

        verify(auditService).restore("players", 10L, ADMIN_ID);
    }

    @Test
    void restore_shouldReturn400WithFailureDTO_whenEntityNotFound() throws Exception {
        User adminUser = new User();
        adminUser.setId(ADMIN_ID);

        when(userService.findByEmail(ADMIN_EMAIL)).thenReturn(adminUser);
        when(auditService.restore("players", 99L, ADMIN_ID)).thenReturn(false);

        mockMvc.perform(post("/api/admin/restore/players/99").principal(AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Entity not found or not deleted"));
    }

    @Test
    void restore_shouldPassAuthenticatedUserIdToAuditService() throws Exception {
        User adminUser = new User();
        adminUser.setId(ADMIN_ID);

        when(userService.findByEmail(ADMIN_EMAIL)).thenReturn(adminUser);
        when(auditService.restore(eq("teams"), eq(7L), eq(ADMIN_ID))).thenReturn(true);

        mockMvc.perform(post("/api/admin/restore/teams/7").principal(AUTH))
                .andExpect(status().isOk());

        // performedBy must be the admin's actual ID — no longer null
        verify(auditService).restore("teams", 7L, ADMIN_ID);
        verify(userService).findByEmail(ADMIN_EMAIL);
    }

    @Test
    void restore_exceptionMappedByControllerAdvice() throws Exception {
        User adminUser = new User();
        adminUser.setId(ADMIN_ID);

        when(userService.findByEmail(ADMIN_EMAIL)).thenReturn(adminUser);
        when(auditService.restore("players", 10L, ADMIN_ID))
                .thenThrow(new RuntimeException("boom"));

        // GlobalExceptionHandler maps RuntimeException → 500 with a JSON ErrorResponse
        mockMvc.perform(post("/api/admin/restore/players/10").principal(AUTH))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }

    // ── GET /audit-log/{entityType}/{entityId} ──

    @Test
    void getEntityHistory_shouldReturn200() throws Exception {
        AuditLogDTO dto = AuditLogDTO.builder()
                .id(3L).entityType("PLAYERS").entityId(10L)
                .action("RESTORE").performedBy(ADMIN_ID)
                .description("Restored player #10")
                .createdAt(LocalDateTime.now())
                .build();
        when(auditService.getEntityHistory("PLAYERS", 10L)).thenReturn(List.of());
        when(auditLogMapper.toDTOList(List.of())).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/admin/audit-log/PLAYERS/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
