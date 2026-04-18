package com.dtached.admin.api.controller;

import com.dtached.admin.application.service.AdminExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/admin/export")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminExportController {

    private final AdminExportService adminExportService;

    @GetMapping("/players")
    public ResponseEntity<byte[]> exportPlayers() {
        return csvResponse(adminExportService.exportPlayersCsv(), "players-export.csv");
    }

    @GetMapping("/teams")
    public ResponseEntity<byte[]> exportTeams() {
        return csvResponse(adminExportService.exportTeamsCsv(), "teams-export.csv");
    }

    @GetMapping("/registrations")
    public ResponseEntity<byte[]> exportRegistrations() {
        return csvResponse(adminExportService.exportRegistrationsCsv(), "event-registrations-export.csv");
    }

    @GetMapping("/payments")
    public ResponseEntity<byte[]> exportPayments() {
        return csvResponse(adminExportService.exportPaymentsCsv(), "payments-export.csv");
    }

    private ResponseEntity<byte[]> csvResponse(String csv, String filename) {
        byte[] bytes = csv.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .contentLength(bytes.length)
                .body(bytes);
    }
}
