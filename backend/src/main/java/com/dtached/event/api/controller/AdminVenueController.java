package com.dtached.event.api.controller;

import com.dtached.event.api.request.VenueCreateRequest;
import com.dtached.event.api.request.VenueUpdateRequest;
import com.dtached.event.api.response.VenueResponse;
import com.dtached.event.application.service.VenueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin CRUD for {@link com.dtached.event.domain.entity.Venue}s.
 * Tournament v2 — A.8 (#730).
 */
@RestController
@RequestMapping("/api/admin/venues")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminVenueController {

    private final VenueService venueService;

    @GetMapping
    public ResponseEntity<List<VenueResponse>> list() {
        return ResponseEntity.ok(venueService.listAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<VenueResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(venueService.getById(id));
    }

    @PostMapping
    public ResponseEntity<VenueResponse> create(@Valid @RequestBody VenueCreateRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(venueService.create(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<VenueResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody VenueUpdateRequest body) {
        return ResponseEntity.ok(venueService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        venueService.softDelete(id);
        return ResponseEntity.noContent().build();
    }
}
