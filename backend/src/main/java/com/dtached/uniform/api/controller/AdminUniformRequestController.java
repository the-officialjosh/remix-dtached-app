package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformFactoryPdfService;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.application.service.UniformRosterCsvExporter;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/uniform-requests")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUniformRequestController {

    private final UniformRequestService service;
    private final UniformRequestMapper mapper;
    private final UniformFactoryPdfService pdfService;
    private final UniformRosterCsvExporter csvExporter;

    @GetMapping
    public ResponseEntity<List<UniformRequestResponse>> list(
            @RequestParam(required = false) UniformRequestStatus status) {
        List<UniformRequestResponse> out = (status == null)
                ? mapper.toResponseList(service.listAll())
                : mapper.toResponseList(service.listByStatus(status));
        return ResponseEntity.ok(out);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UniformRequestResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(mapper.toResponse(service.getById(id)));
    }

    /**
     * Factory-order PDF: one-page A4 with team, shipping address, design
     * choices, and the locked roster snapshot. Returned as a binary
     * download for admins to forward to the manufacturer.
     */
    @GetMapping(value = "/{id}/factory-pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> factoryPdf(@PathVariable Long id) {
        byte[] pdf = pdfService.renderFactoryPdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"uniform-request-" + id + ".pdf\"")
                .body(pdf);
    }

    /**
     * Roster-only CSV export — name, number, jersey size, shorts size.
     * Useful when the factory (or Dtached staff) wants a spreadsheet-friendly
     * copy of the locked roster without the rest of the PDF layout.
     */
    @GetMapping(value = "/{id}/roster.csv", produces = "text/csv")
    public ResponseEntity<String> rosterCsv(@PathVariable Long id) {
        String csv = csvExporter.exportRoster(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"uniform-roster-" + id + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
