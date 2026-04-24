package com.dtached.sponsor.api.controller;

import com.dtached.sponsor.api.dto.request.SponsorPlacementCreateRequest;
import com.dtached.sponsor.api.dto.request.SponsorPlacementUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorPlacementResponse;
import com.dtached.sponsor.application.service.SponsorPlacementService;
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
 * Admin CRUD for per-event sponsor placements. The public listing lives on
 * {@link PublicEventSponsorController} — they share the service layer.
 */
@RestController
@RequestMapping("/api/admin/sponsor-placements")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSponsorPlacementController {

    private final SponsorPlacementService placementService;

    @GetMapping("/events/{eventId}")
    public ResponseEntity<List<SponsorPlacementResponse>> listByEvent(@PathVariable Long eventId) {
        return ResponseEntity.ok(placementService.listByEvent(eventId));
    }

    @PostMapping
    public ResponseEntity<SponsorPlacementResponse> create(
            @Valid @RequestBody SponsorPlacementCreateRequest body) {
        SponsorPlacementResponse created = placementService.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<SponsorPlacementResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SponsorPlacementUpdateRequest body) {
        return ResponseEntity.ok(placementService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        placementService.softDelete(id);
        return ResponseEntity.noContent().build();
    }
}
