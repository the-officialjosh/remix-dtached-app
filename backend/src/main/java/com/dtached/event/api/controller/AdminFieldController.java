package com.dtached.event.api.controller;

import com.dtached.event.api.request.FieldBulkConditionUpdateRequest;
import com.dtached.event.api.request.FieldVenueCreateRequest;
import com.dtached.event.api.request.FieldVenueUpdateRequest;
import com.dtached.event.api.response.FieldVenueResponse;
import com.dtached.event.application.service.FieldVenueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin CRUD for venue-scoped {@link com.dtached.event.domain.entity.Field}s
 * plus the bulk-condition-update endpoint used after rain. Tournament v2
 * — A.8 (#730).
 */
@RestController
@RequestMapping("/api/admin/fields")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminFieldController {

    private final FieldVenueService fieldVenueService;

    @GetMapping
    public ResponseEntity<List<FieldVenueResponse>> list(@RequestParam Long venueId) {
        return ResponseEntity.ok(fieldVenueService.listByVenue(venueId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FieldVenueResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(fieldVenueService.getById(id));
    }

    @PostMapping
    public ResponseEntity<FieldVenueResponse> create(@Valid @RequestBody FieldVenueCreateRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fieldVenueService.create(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<FieldVenueResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody FieldVenueUpdateRequest body) {
        return ResponseEntity.ok(fieldVenueService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        fieldVenueService.softDelete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<FieldVenueResponse>> bulkUpdateCondition(
            @Valid @RequestBody FieldBulkConditionUpdateRequest body) {
        return ResponseEntity.ok(fieldVenueService.bulkUpdateCondition(body));
    }
}
