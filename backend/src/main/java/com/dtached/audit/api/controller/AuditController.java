package com.dtached.audit.api.controller;

import com.dtached.audit.api.response.AuditLogDTO;
import com.dtached.audit.api.response.RestoreResponseDTO;
import com.dtached.audit.infrastructure.mapper.AuditLogMapper;
import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditService auditService;
    private final AuditLogMapper auditLogMapper;
    private final UserService userService;

    @GetMapping("/audit-log")
    public ResponseEntity<Page<AuditLogDTO>> getAuditLog(
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(auditService.getAuditLog(entityType, page, size).map(auditLogMapper::toDTO));
    }

    @GetMapping("/trash")
    public ResponseEntity<Page<AuditLogDTO>> getTrash(
            @RequestParam(required = false) String entityType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(auditService.getTrash(entityType, page, size).map(auditLogMapper::toDTO));
    }

    @PostMapping("/restore/{entityType}/{entityId}")
    public ResponseEntity<RestoreResponseDTO> restore(
            @PathVariable String entityType,
            @PathVariable Long entityId,
            Authentication authentication
    ) {
        Long performedBy = userService.findByEmail(authentication.getName()).getId();
        boolean restored = auditService.restore(entityType, entityId, performedBy);
        if (restored) {
            return ResponseEntity.ok(RestoreResponseDTO.builder()
                    .success(true)
                    .message("Entity restored")
                    .build());
        }
        return ResponseEntity.badRequest().body(RestoreResponseDTO.builder()
                .success(false)
                .message("Entity not found or not deleted")
                .build());
    }

    @GetMapping("/audit-log/{entityType}/{entityId}")
    public ResponseEntity<List<AuditLogDTO>> getEntityHistory(
            @PathVariable String entityType,
            @PathVariable Long entityId
    ) {
        return ResponseEntity.ok(auditLogMapper.toDTOList(auditService.getEntityHistory(entityType, entityId)));
    }
}
