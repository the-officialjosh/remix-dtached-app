package com.dtached.audit.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO for AuditLog entries returned from AuditController.
 * Exposes only safe, consumer-facing fields — excludes no internal-only fields
 * (all entity fields are audit-appropriate) but wraps for contract stability.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogDTO {
    private Long id;
    private String entityType;
    private Long entityId;
    private String action;
    private Long performedBy;
    private Map<String, Object> previousData;
    private String description;
    private LocalDateTime createdAt;
}
