package com.dtached.event.api.controller;

import com.dtached.event.api.request.GenerateDoubleElimBracketRequest;
import com.dtached.event.api.response.BracketResponseDTO;
import com.dtached.event.application.service.DoubleEliminationBracketGeneratorService;
import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.infrastructure.mapper.BracketMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST surface for bracket generation.
 *
 * <p>References issue #765 — Tournament v2 B.9.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/events/{eventId}/brackets")
@RequiredArgsConstructor
public class BracketController {

    private final DoubleEliminationBracketGeneratorService generatorService;
    private final BracketMapper bracketMapper;

    @PostMapping("/double-elim")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BracketResponseDTO> generateDoubleElim(
            @PathVariable Long eventId,
            @Valid @RequestBody GenerateDoubleElimBracketRequest request) {
        Bracket bracket = generatorService.generate(eventId, request.getSeededTeamIds());
        return ResponseEntity.status(HttpStatus.CREATED).body(bracketMapper.toDTO(bracket));
    }
}
