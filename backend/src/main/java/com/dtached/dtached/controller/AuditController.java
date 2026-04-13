package com.dtached.dtached.controller;

import com.dtached.dtached.model.AuditLog;
import com.dtached.dtached.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditService auditService;

    @GetMapping("/audit-log")
    public ResponseEntity<Page<AuditLog>> getAuditLog(
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(auditService.getAuditLog(entityType, page, size));
    }

    @GetMapping("/trash")
    public ResponseEntity<Page<AuditLog>> getTrash(
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(auditService.getTrash(entityType, page, size));
    }

    @PostMapping("/restore/{entityType}/{entityId}")
    public ResponseEntity<Map<String, Object>> restore(
            @PathVariable String entityType,
            @PathVariable Long entityId,
            Authentication authentication
    ) {
        // performedBy = extract userId from auth later; for now just log
        boolean restored = auditService.restore(entityType, entityId, null);
        if (restored) {
            return ResponseEntity.ok(Map.of("success", true, "message", "Entity restored"));
        }
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Entity not found or not deleted"));
    }

    @GetMapping("/audit-log/{entityType}/{entityId}")
    public ResponseEntity<List<AuditLog>> getEntityHistory(
            @PathVariable String entityType,
            @PathVariable Long entityId
    ) {
        return ResponseEntity.ok(auditService.getEntityHistory(entityType, entityId));
    }
}
