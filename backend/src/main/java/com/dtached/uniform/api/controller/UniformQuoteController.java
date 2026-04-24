package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.dto.request.SendQuoteRequest;
import com.dtached.uniform.api.dto.response.UniformRequestResponse;
import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformQuoteService;
import com.dtached.uniform.domain.entity.UniformRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only endpoints for sending / revising a quote on a uniform request
 * (issue #101, Plan 3).
 */
@RestController
@RequestMapping("/api/admin/uniform-requests")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UniformQuoteController {

    private final UniformQuoteService service;
    private final UniformRequestMapper mapper;

    @PostMapping("/{id}/quote")
    public ResponseEntity<UniformRequestResponse> sendQuote(
            @PathVariable Long id,
            @Valid @RequestBody SendQuoteRequest body,
            Authentication auth) {
        UniformRequest saved = service.sendQuote(
                id,
                body.amountCents(),
                body.currency(),
                // null = preserve existing notes; empty string = clear them.
                // See UniformQuoteService.sendQuote (issue #101 code review — Important #3).
                body.quoteNotes(),
                auth.getName());
        return ResponseEntity.ok(mapper.toResponse(saved));
    }
}
