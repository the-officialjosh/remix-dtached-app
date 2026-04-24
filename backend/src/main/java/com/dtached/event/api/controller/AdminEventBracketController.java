package com.dtached.event.api.controller;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.GenerateBracketFromStandingsRequest;
import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.application.service.BracketGenerationOrchestrator;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.infrastructure.mapper.BracketMapper;
import com.dtached.event.infrastructure.mapper.StandingsMapper;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin orchestration surface for the "generate bracket from standings"
 * workflow. Wraps the B.1/B.3 seeding pipeline and the B.8–B.10 bracket
 * generators behind two high-level actions so ops can drive the whole
 * flow without wiring up individual services from the client.
 *
 * <p>Issue #774 — Tournament v2 B.11.
 */
@RestController
@RequestMapping("/api/admin/events/{eventId}")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEventBracketController {

    private final BracketGenerationOrchestrator orchestrator;
    private final StandingsMapper               standingsMapper;
    private final BracketMapper                 bracketMapper;
    private final AuditService                  auditService;

    @PostMapping("/standings/recompute")
    public ResponseEntity<List<StandingsRowDTO>> recomputeStandings(@PathVariable Long eventId) {
        List<StandingsEntry> rows = orchestrator.recomputeStandingsAndSeeds(eventId);

        auditService.logAction(
                "TOURNAMENT_EVENT", eventId, "STANDINGS_RECOMPUTE",
                null,
                auditService.buildSnapshot("rowCount", rows.size()),
                "Admin recomputed standings and seeds for event #" + eventId);

        return ResponseEntity.ok(rows.stream().map(standingsMapper::toRowDTO).toList());
    }

    @PostMapping("/bracket/generate")
    public ResponseEntity<BracketResponseDTO> generateBracket(
            @PathVariable Long eventId,
            @Valid @RequestBody GenerateBracketFromStandingsRequest body) {

        Bracket bracket = orchestrator.generateBracket(
                eventId, body.bracketType(), body.seededTeamIds());

        auditService.logAction(
                "TOURNAMENT_EVENT", eventId, "BRACKET_GENERATE",
                null,
                auditService.buildSnapshot(
                        "bracketType", body.bracketType().name(),
                        "seedCount", body.seededTeamIds() == null ? 0 : body.seededTeamIds().size()),
                "Admin generated " + body.bracketType() + " bracket for event #" + eventId);

        return ResponseEntity.status(HttpStatus.CREATED).body(bracketMapper.toDTO(bracket));
    }
}
