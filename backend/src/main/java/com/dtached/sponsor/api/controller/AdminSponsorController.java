package com.dtached.sponsor.api.controller;

import com.dtached.sponsor.api.dto.request.SponsorCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorResponse;
import com.dtached.sponsor.application.service.SponsorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin CRUD for global sponsors. Per-event placements live on a separate
 * controller (J.3).
 */
@RestController
@RequestMapping("/api/admin/sponsors")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSponsorController {

    private final SponsorService sponsorService;

    @GetMapping
    public ResponseEntity<List<SponsorResponse>> list() {
        return ResponseEntity.ok(sponsorService.listAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<SponsorResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(sponsorService.getById(id));
    }

    @PostMapping
    public ResponseEntity<SponsorResponse> create(@Valid @RequestBody SponsorCreateRequest body) {
        SponsorResponse created = sponsorService.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<SponsorResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SponsorUpdateRequest body) {
        return ResponseEntity.ok(sponsorService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sponsorService.softDelete(id);
        return ResponseEntity.noContent().build();
    }
}
