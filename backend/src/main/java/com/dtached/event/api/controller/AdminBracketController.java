package com.dtached.event.api.controller;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.CorrectBracketWinnerRequest;
import com.dtached.event.application.service.AdminBracketCorrectionService;
import com.dtached.event.domain.entity.BracketCorrection;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Admin write endpoints for bracket corrections.
 *
 * <p>Exposes a manual winner-override workflow for a single {@link
 * com.dtached.event.domain.entity.BracketNode}. The override persists a
 * {@link BracketCorrection} audit row and also writes an {@code audit_log}
 * entry (best-effort, never rolls back the correction).
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
@RestController
@RequestMapping("/api/admin/bracket")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminBracketController {

    private final AdminBracketCorrectionService correctionService;
    private final AuditService                  auditService;

    @PatchMapping("/nodes/{nodeId}/winner")
    public ResponseEntity<Void> correctWinner(
            @PathVariable Long nodeId,
            @Valid @RequestBody CorrectBracketWinnerRequest body) {

        BracketCorrection correction = correctionService.correctWinner(
                nodeId, body.newWinnerTeamId(), null, body.reason());

        auditService.logAction(
                "BRACKET_NODE",
                nodeId,
                "WINNER_CORRECTION",
                null,
                auditService.buildSnapshot(
                        "oldWinnerTeamId",
                        correction.getOldWinnerTeam() == null ? null : correction.getOldWinnerTeam().getId(),
                        "newWinnerTeamId", body.newWinnerTeamId(),
                        "reason", body.reason() == null ? "" : body.reason()),
                "Admin overrode winner on bracket node #" + nodeId);

        return ResponseEntity.noContent().build();
    }
}
