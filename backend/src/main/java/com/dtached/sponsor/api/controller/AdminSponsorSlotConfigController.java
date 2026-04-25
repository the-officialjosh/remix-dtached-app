package com.dtached.sponsor.api.controller;

import com.dtached.sponsor.api.dto.request.SponsorSlotConfigUpdateRequest;
import com.dtached.sponsor.api.dto.response.SponsorSlotConfigResponse;
import com.dtached.sponsor.application.service.SponsorSlotConfigService;
import com.dtached.sponsor.domain.enums.SponsorSlot;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin endpoints for the per-slot {@code max_placements} cap (J.5 / #842).
 * Read all 8 rows, or update one row keyed by its
 * {@link com.dtached.sponsor.domain.enums.SponsorSlot SponsorSlot} enum
 * value.
 *
 * <p>No POST/DELETE — rows are seeded by V120 and always exist.
 */
@RestController
@RequestMapping("/api/admin/sponsor-slot-config")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSponsorSlotConfigController {

    private final SponsorSlotConfigService service;

    @GetMapping
    public ResponseEntity<List<SponsorSlotConfigResponse>> list() {
        return ResponseEntity.ok(service.listAll());
    }

    @PatchMapping("/{slot}")
    public ResponseEntity<SponsorSlotConfigResponse> update(
            @PathVariable SponsorSlot slot,
            @Valid @RequestBody SponsorSlotConfigUpdateRequest body) {
        return ResponseEntity.ok(service.update(slot, body));
    }
}
