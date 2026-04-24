package com.dtached.event.api.controller;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.OverrideSeedRequest;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.application.service.StandingsService;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.infrastructure.mapper.StandingsMapper;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Admin write endpoints for standings seeding.
 *
 * <p>Currently exposes the manual seed override workflow (B.6). The override
 * also emits an audit-log entry so ops can trace who changed what and why;
 * the audit write is best-effort and never rolls back the override.
 *
 * <p>Issue #753 — Tournament v2 B.6.
 */
@RestController
@RequestMapping("/api/admin/standings")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminStandingsController {

    private final StandingsService standingsService;
    private final StandingsMapper  standingsMapper;
    private final AuditService     auditService;

    @PatchMapping("/{entryId}/seed")
    public ResponseEntity<StandingsRowDTO> overrideSeed(
            @PathVariable Long entryId,
            @Valid @RequestBody OverrideSeedRequest body) {

        StandingsEntry saved = standingsService.overrideSeed(entryId, body.newSeed(), body.reason());

        auditService.logAction(
                "STANDINGS_ENTRY",
                entryId,
                "SEED_OVERRIDE",
                null,
                auditService.buildSnapshot(
                        "newSeed", body.newSeed(),
                        "reason", body.reason() == null ? "" : body.reason()),
                "Admin set seed=" + body.newSeed() + " on standings entry #" + entryId);

        return ResponseEntity.ok(standingsMapper.toRowDTO(saved));
    }
}
