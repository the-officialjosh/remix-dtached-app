package com.dtached.admin.api.controller;

import com.dtached.admin.api.response.ReconciliationResponse;
import com.dtached.admin.application.service.AdminReconciliationService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Admin reconciliation read-only endpoints — one row per payment in the
 * window, tagged with a discrepancy type when it fails one of the
 * reconciliation invariants. See issue #856.
 */
@RestController
@RequestMapping("/api/admin/reconciliation")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminReconciliationController {

    private final AdminReconciliationService adminReconciliationService;

    @GetMapping
    public ResponseEntity<ReconciliationResponse> reconcile(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(value = "status", required = false) String status
    ) {
        return ResponseEntity.ok(adminReconciliationService.reconcile(from, to, status));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(value = "status", required = false) String status
    ) {
        String csv = adminReconciliationService.reconcileCsv(from, to, status);
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reconciliation-export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .contentLength(bytes.length)
                .body(bytes);
    }
}
