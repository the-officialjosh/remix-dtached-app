package com.dtached.audit.application.service;

import com.dtached.audit.domain.entity.AuditLog;
import com.dtached.audit.infrastructure.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final JdbcTemplate jdbcTemplate;

    /**
     * Log an action to the audit trail. Audit is best-effort observability —
     * persistence failures are swallowed so they never roll back the caller's
     * transaction. #618
     */
    public void logAction(String entityType, Long entityId, String action,
                          Long performedBy, Map<String, Object> previousData, String description) {
        try {
            AuditLog entry = AuditLog.builder()
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .performedBy(performedBy)
                    .previousData(previousData)
                    .description(description)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditLogRepository.save(entry);
            log.info("AUDIT: {} {} #{} by user #{} — {}", action, entityType, entityId, performedBy, description);
        } catch (DataAccessException e) {
            log.warn("Failed to persist audit entry (type={}, action={}): {}",
                    entityType, action, e.getMessage());
        }
    }

    /**
     * Soft-delete an entity by setting deleted_at.
     */
    public void softDelete(String tableName, Long entityId, Long performedBy, Map<String, Object> snapshot) {
        // Log before deleting
        logAction(tableName.toUpperCase(), entityId, "DELETE", performedBy, snapshot,
                "Soft-deleted " + tableName + " #" + entityId);

        // Set deleted_at
        jdbcTemplate.update(
                "UPDATE " + sanitizeTableName(tableName) + " SET deleted_at = NOW() WHERE id = ?",
                entityId
        );
    }

    /**
     * Restore a soft-deleted entity.
     */
    public boolean restore(String tableName, Long entityId, Long performedBy) {
        String safe = sanitizeTableName(tableName);

        // Check if it exists and is soft-deleted
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + safe + " WHERE id = ? AND deleted_at IS NOT NULL",
                Integer.class, entityId
        );

        if (count == null || count == 0) {
            return false;
        }

        jdbcTemplate.update("UPDATE " + safe + " SET deleted_at = NULL WHERE id = ?", entityId);

        logAction(tableName.toUpperCase(), entityId, "RESTORE", performedBy, null,
                "Restored " + tableName + " #" + entityId);

        return true;
    }

    /**
     * Get paginated audit log.
     */
    public Page<AuditLog> getAuditLog(String entityType, int page, int size) {
        PageRequest pageReq = PageRequest.of(page, size);
        if (entityType != null && !entityType.isBlank()) {
            return auditLogRepository.findByEntityTypeIgnoreCaseOrderByCreatedAtDesc(entityType, pageReq);
        }
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageReq);
    }

    /**
     * Get trash (deleted items).
     */
    public Page<AuditLog> getTrash(String entityType, int page, int size) {
        PageRequest pageReq = PageRequest.of(page, size);
        if (entityType != null && !entityType.isBlank()) {
            return auditLogRepository.findDeletedByType(entityType, pageReq);
        }
        return auditLogRepository.findDeleted(pageReq);
    }

    /**
     * Get history for a specific entity.
     */
    public List<AuditLog> getEntityHistory(String entityType, Long entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId);
    }

    /**
     * Build a snapshot map from a generic entity for audit logging.
     */
    public Map<String, Object> buildSnapshot(Object... keyValues) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length - 1; i += 2) {
            snapshot.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return snapshot;
    }

    // Prevent SQL injection with table name whitelist
    private String sanitizeTableName(String name) {
        String lower = name.toLowerCase().replace("-", "_");
        return switch (lower) {
            case "players", "player" -> "players";
            case "teams", "team" -> "teams";
            case "tournament_events", "event", "events" -> "tournament_events";
            case "users", "user" -> "users";
            case "games", "game" -> "games";
            default -> throw new IllegalArgumentException("Invalid table: " + name);
        };
    }
}
