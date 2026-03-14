package com.dtached.dtached.controller;

import com.dtached.dtached.config.SecurityConfig;
import com.dtached.dtached.model.AuditLog;
import com.dtached.dtached.security.CustomUserDetailsService;
import com.dtached.dtached.security.JwtAuthFilter;
import com.dtached.dtached.security.JwtService;
import com.dtached.dtached.service.AuditService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuditController.class)
@Import(SecurityConfig.class)
class AuditControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private AuditService auditService;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private JwtAuthFilter jwtAuthFilter;
    @MockitoBean private CustomUserDetailsService userDetailsService;

    private AuditLog sampleLog() {
        AuditLog log = new AuditLog();
        log.setId(1L);
        log.setEntityType("PLAYERS");
        log.setEntityId(10L);
        log.setAction("CREATE");
        log.setDescription("Created player");
        log.setCreatedAt(LocalDateTime.now());
        return log;
    }

    // ─── GET /api/admin/audit-log ───

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void getAuditLog_shouldReturnPageOfLogs() throws Exception {
        when(auditService.getAuditLog(isNull(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(sampleLog())));

        mockMvc.perform(get("/api/admin/audit-log"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].entityType").value("PLAYERS"));
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void getAuditLog_shouldFilterByEntityType() throws Exception {
        when(auditService.getAuditLog(eq("TEAMS"), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/admin/audit-log?entityType=TEAMS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    @WithMockUser(username = "player@test.com", roles = {"PLAYER"})
    void getAuditLog_shouldReject403ForNonAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/audit-log"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAuditLog_shouldReject401WhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/admin/audit-log"))
                .andExpect(status().isUnauthorized());
    }

    // ─── GET /api/admin/trash ───

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void getTrash_shouldReturnDeletedEntities() throws Exception {
        when(auditService.getTrash(isNull(), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(sampleLog())));

        mockMvc.perform(get("/api/admin/trash"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    @WithMockUser(username = "coach@test.com", roles = {"COACH"})
    void getTrash_shouldReject403ForNonAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/trash"))
                .andExpect(status().isForbidden());
    }

    // ─── POST /api/admin/restore/{entityType}/{entityId} ───

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void restore_shouldReturn200OnSuccess() throws Exception {
        when(auditService.restore("players", 1L, null)).thenReturn(true);

        mockMvc.perform(post("/api/admin/restore/players/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Entity restored"));
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void restore_shouldReturn400WhenEntityNotFound() throws Exception {
        when(auditService.restore("players", 999L, null)).thenReturn(false);

        mockMvc.perform(post("/api/admin/restore/players/999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @WithMockUser(username = "player@test.com", roles = {"PLAYER"})
    void restore_shouldReject403ForNonAdmin() throws Exception {
        mockMvc.perform(post("/api/admin/restore/players/1"))
                .andExpect(status().isForbidden());
    }

    // ─── GET /api/admin/audit-log/{entityType}/{entityId} ───

    @Test
    @WithMockUser(username = "admin@test.com", roles = {"ADMIN"})
    void getEntityHistory_shouldReturnList() throws Exception {
        when(auditService.getEntityHistory("PLAYERS", 10L)).thenReturn(List.of(sampleLog()));

        mockMvc.perform(get("/api/admin/audit-log/PLAYERS/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].action").value("CREATE"));
    }

    @Test
    @WithMockUser(username = "staff@test.com", roles = {"STAFF"})
    void getEntityHistory_shouldReject403ForStaff() throws Exception {
        mockMvc.perform(get("/api/admin/audit-log/PLAYERS/10"))
                .andExpect(status().isForbidden());
    }
}
