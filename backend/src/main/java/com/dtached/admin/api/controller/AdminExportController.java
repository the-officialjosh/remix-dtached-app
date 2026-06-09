package com.dtached.admin.api.controller;

import com.dtached.admin.application.service.AdminExportService;
import com.dtached.admin.application.service.PlayerContactSheetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/export")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminExportController {

    private final AdminExportService adminExportService;
    private final PlayerContactSheetService playerContactSheetService;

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

    /**
     * K.11 (#858) — CSV of team onboarding requests for the admin review
     * pipeline (APPLIED / APPROVED / REJECTED).
     */
    @GetMapping("/team-onboarding-requests")
    public ResponseEntity<byte[]> exportTeamOnboardingRequests() {
        return csvResponse(
                adminExportService.exportTeamOnboardingRequestsCsv(),
                "team-onboarding-requests-export.csv");
    }

    /**
     * K.11 (#858) — CSV snapshot of the admin ops overview counters.
     */
    @GetMapping("/ops-overview")
    public ResponseEntity<byte[]> exportOpsOverview() {
        return csvResponse(
                adminExportService.exportOpsOverviewCsv(),
                "ops-overview-export.csv");
    }

    /**
     * Build the per-team player contact sheet (HTML table + CSV attachments)
     * and email it to the configured admin inbox. POST because it has the
     * side effect of sending mail; returns a summary the UI shows in a toast.
     */
    @PostMapping("/players/email")
    public ResponseEntity<Map<String, Object>> emailPlayerContactSheet(Authentication auth) {
        return ResponseEntity.ok(playerContactSheetService.emailContactSheet(auth.getName()));
    }

    /**
     * Build a per-segment people contact sheet (players / coaches / all) and email
     * it to the configured admin inbox. POST because it sends mail; returns a
     * summary the UI shows in a toast.
     */
    @PostMapping("/people/email")
    public ResponseEntity<Map<String, Object>> emailPeopleContactSheet(
            @RequestParam(defaultValue = "players") String segment, Authentication auth) {
        return ResponseEntity.ok(playerContactSheetService.emailContactSheet(auth.getName(), segment));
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
