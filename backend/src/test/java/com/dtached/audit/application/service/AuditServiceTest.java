package com.dtached.audit.application.service;

import com.dtached.audit.domain.entity.AuditLog;
import com.dtached.audit.infrastructure.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.player.domain.entity.Player;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock private AuditLogRepository auditLogRepository;
    @Mock private JdbcTemplate jdbcTemplate;

    @InjectMocks private AuditService auditService;

    // ─── logAction ───

    @Test
    void logAction_shouldSaveAuditEntry() {
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

        auditService.logAction("PLAYERS", 1L, "CREATE", 10L,
                Map.of("name", "Test Player"), "Created player");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        AuditLog saved = captor.getValue();

        assertEquals("PLAYERS", saved.getEntityType());
        assertEquals(1L, saved.getEntityId());
        assertEquals("CREATE", saved.getAction());
        assertEquals(10L, saved.getPerformedBy());
        assertEquals("Created player", saved.getDescription());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getPreviousData());
    }

    @Test
    void logAction_shouldAcceptNullEntityId() {
        // #618 — auth-failure audits legitimately have no target entity when the
        // user is not yet resolved (OAuth flows, password with unknown email).
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

        auditService.logAction("USER", null, "AUTH_FAILED", null,
                Map.of("reason", "INVALID_CREDENTIALS"), "Login failed");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertNull(captor.getValue().getEntityId());
    }

    @Test
    void logAction_shouldSwallowPersistenceFailures() {
        // #618 — audit is best-effort observability. A DB failure here must not
        // propagate, or the outer transaction rolls back and a clean 401/409
        // mutates into a 500.
        when(auditLogRepository.save(any(AuditLog.class)))
                .thenThrow(new DataIntegrityViolationException("simulated constraint"));

        assertDoesNotThrow(() ->
                auditService.logAction("USER", 1L, "AUTH_FAILED", null, null, "desc"));
    }

    @Test
    void logAction_shouldHandleNullPreviousData() {
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

        auditService.logAction("TEAMS", 5L, "DELETE", 1L, null, "Deleted team");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertNull(captor.getValue().getPreviousData());
    }

    // ─── softDelete ───

    @Test
    void softDelete_shouldSetDeletedAtAndLogAction() {
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jdbcTemplate.update(anyString(), any(Object.class))).thenReturn(1);

        Map<String, Object> snapshot = Map.of("name", "Player Name");
        auditService.softDelete("players", 1L, 10L, snapshot);

        // Should log the action
        verify(auditLogRepository).save(any(AuditLog.class));
        // Should update deleted_at
        verify(jdbcTemplate).update(contains("SET deleted_at"), eq(1L));
    }

    @Test
    void softDelete_shouldSanitizeTableName() {
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jdbcTemplate.update(anyString(), any(Object.class))).thenReturn(1);

        auditService.softDelete("player", 1L, 10L, Map.of());

        // "player" should be sanitized to "players"
        verify(jdbcTemplate).update(contains("players"), eq(1L));
    }

    @Test
    void softDelete_shouldRejectInvalidTableName() {
        assertThrows(IllegalArgumentException.class,
                () -> auditService.softDelete("admin_secrets; DROP TABLE users;", 1L, 10L, Map.of()));
    }

    // ─── restore ───

    @Test
    void restore_shouldClearDeletedAtAndLogAction() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object.class))).thenReturn(1);
        when(jdbcTemplate.update(anyString(), any(Object.class))).thenReturn(1);
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

        boolean result = auditService.restore("players", 1L, 10L);

        assertTrue(result);
        // Should SET deleted_at = NULL
        verify(jdbcTemplate).update(contains("deleted_at = NULL"), eq(1L));
        // Should log the RESTORE action
        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());
        assertEquals("RESTORE", captor.getValue().getAction());
    }

    @Test
    void restore_shouldReturnFalseWhenEntityNotDeleted() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object.class))).thenReturn(0);

        boolean result = auditService.restore("players", 999L, 10L);

        assertFalse(result);
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void restore_shouldReturnFalseWhenCountIsNull() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object.class))).thenReturn(null);

        boolean result = auditService.restore("players", 1L, 10L);

        assertFalse(result);
    }

    @Test
    void restore_shouldRejectInvalidTableName() {
        assertThrows(IllegalArgumentException.class,
                () -> auditService.restore("hacked_table", 1L, 10L));
    }

    // ─── getAuditLog ───

    @Test
    void getAuditLog_shouldReturnAllWhenNoFilter() {
        Page<AuditLog> mockPage = new PageImpl<>(List.of());
        when(auditLogRepository.findAllByOrderByCreatedAtDesc(any(PageRequest.class))).thenReturn(mockPage);

        Page<AuditLog> result = auditService.getAuditLog(null, 0, 10);

        assertNotNull(result);
        verify(auditLogRepository).findAllByOrderByCreatedAtDesc(any(PageRequest.class));
    }

    @Test
    void getAuditLog_shouldFilterByEntityType() {
        Page<AuditLog> mockPage = new PageImpl<>(List.of());
        when(auditLogRepository.findByEntityTypeIgnoreCaseOrderByCreatedAtDesc(
                eq("PLAYERS"), any(PageRequest.class))).thenReturn(mockPage);

        Page<AuditLog> result = auditService.getAuditLog("PLAYERS", 0, 10);

        assertNotNull(result);
        verify(auditLogRepository).findByEntityTypeIgnoreCaseOrderByCreatedAtDesc(eq("PLAYERS"), any());
    }

    @Test
    void getAuditLog_shouldTreatBlankFilterAsNoFilter() {
        Page<AuditLog> mockPage = new PageImpl<>(List.of());
        when(auditLogRepository.findAllByOrderByCreatedAtDesc(any(PageRequest.class))).thenReturn(mockPage);

        auditService.getAuditLog("", 0, 10);

        verify(auditLogRepository).findAllByOrderByCreatedAtDesc(any(PageRequest.class));
    }

    // ─── getTrash ───

    @Test
    void getTrash_shouldReturnAllDeletedWhenNoFilter() {
        Page<AuditLog> mockPage = new PageImpl<>(List.of());
        when(auditLogRepository.findDeleted(any(PageRequest.class))).thenReturn(mockPage);

        auditService.getTrash(null, 0, 10);

        verify(auditLogRepository).findDeleted(any(PageRequest.class));
    }

    @Test
    void getTrash_shouldFilterByType() {
        Page<AuditLog> mockPage = new PageImpl<>(List.of());
        when(auditLogRepository.findDeletedByType(eq("TEAMS"), any(PageRequest.class))).thenReturn(mockPage);

        auditService.getTrash("TEAMS", 0, 10);

        verify(auditLogRepository).findDeletedByType(eq("TEAMS"), any());
    }

    // ─── getEntityHistory ───

    @Test
    void getEntityHistory_shouldReturnListOrderedByDate() {
        when(auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc("PLAYERS", 1L))
                .thenReturn(List.of());

        List<AuditLog> history = auditService.getEntityHistory("PLAYERS", 1L);

        assertNotNull(history);
        verify(auditLogRepository).findByEntityTypeAndEntityIdOrderByCreatedAtDesc("PLAYERS", 1L);
    }

    // ─── buildSnapshot ───

    @Test
    void buildSnapshot_shouldCreateMapFromKeyValuePairs() {
        Map<String, Object> snapshot = auditService.buildSnapshot(
                "name", "TestPlayer",
                "team", "Warriors",
                "number", 42
        );

        assertEquals("TestPlayer", snapshot.get("name"));
        assertEquals("Warriors", snapshot.get("team"));
        assertEquals(42, snapshot.get("number"));
    }

    @Test
    void buildSnapshot_shouldHandleEmptyInput() {
        Map<String, Object> snapshot = auditService.buildSnapshot();

        assertNotNull(snapshot);
        assertTrue(snapshot.isEmpty());
    }

    // ─── Table Name Sanitization ───

    @Test
    void sanitizeTableName_shouldAcceptValidTableNames() {
        // These should not throw
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jdbcTemplate.update(anyString(), any(Object.class))).thenReturn(1);

        assertDoesNotThrow(() -> auditService.softDelete("players", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("teams", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("tournament_events", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("users", 1L, 1L, Map.of()));
        // A.5 / #727 — games can be referenced by name for score-override audit trail.
        assertDoesNotThrow(() -> auditService.softDelete("games", 1L, 1L, Map.of()));
    }

    @Test
    void sanitizeTableName_shouldAcceptSingularForms() {
        when(auditLogRepository.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jdbcTemplate.update(anyString(), any(Object.class))).thenReturn(1);

        assertDoesNotThrow(() -> auditService.softDelete("player", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("team", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("event", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("user", 1L, 1L, Map.of()));
        assertDoesNotThrow(() -> auditService.softDelete("game", 1L, 1L, Map.of()));
    }

    @Test
    void sanitizeTableName_shouldRejectSqlInjectionAttempts() {
        assertThrows(IllegalArgumentException.class,
                () -> auditService.softDelete("players; DROP TABLE users", 1L, 1L, Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> auditService.softDelete("' OR 1=1 --", 1L, 1L, Map.of()));
        assertThrows(IllegalArgumentException.class,
                () -> auditService.softDelete("audit_log", 1L, 1L, Map.of()));
    }
}
