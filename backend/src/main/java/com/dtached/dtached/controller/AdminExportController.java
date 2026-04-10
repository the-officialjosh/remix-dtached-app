package com.dtached.dtached.controller;

import com.dtached.dtached.model.*;
import com.dtached.dtached.repository.*;
import com.dtached.dtached.service.CsvExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/admin/export")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminExportController {

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final PaymentRepository paymentRepository;
    private final CsvExportService csvExportService;

    @GetMapping("/players")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportPlayers() {
        List<Player> players = playerRepository.findAll();
        return csvResponse(csvExportService.exportPlayers(players), "players-export.csv");
    }

    @GetMapping("/teams")
    public ResponseEntity<byte[]> exportTeams() {
        List<Team> teams = teamRepository.findAll();
        return csvResponse(csvExportService.exportTeams(teams), "teams-export.csv");
    }

    @GetMapping("/registrations")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportRegistrations() {
        List<EventRegistration> registrations = eventRegistrationRepository.findAll();
        return csvResponse(csvExportService.exportRegistrations(registrations), "event-registrations-export.csv");
    }

    @GetMapping("/payments")
    public ResponseEntity<byte[]> exportPayments() {
        List<Payment> payments = paymentRepository.findAll();
        return csvResponse(csvExportService.exportPayments(payments), "payments-export.csv");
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
