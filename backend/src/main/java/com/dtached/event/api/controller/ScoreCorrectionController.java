package com.dtached.event.api.controller;

import com.dtached.auth.application.service.UserService;
import com.dtached.event.api.request.ScoreCorrectionRequest;
import com.dtached.event.api.response.ScoreCorrectionResponse;
import com.dtached.event.application.service.ScoreCorrectionService;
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
 * Staff-only endpoint for applying score corrections with an immutable
 * audit trail (plan C.11 / #805). The SCORER per-event scope is layered
 * in via {@code @PreAuthorize} alongside the existing staff/admin guard —
 * #814 (C.12) wires SCORER as a first-class grant; until that lands, the
 * class-level check keeps parity with the scoring portal.
 */
@RestController
@RequestMapping("/api/events/{eventId}/games/{gameId}")
@PreAuthorize("@staffPermissionEvaluator.isStaffOrAdmin(authentication)")
@RequiredArgsConstructor
public class ScoreCorrectionController {

    private final ScoreCorrectionService scoreCorrectionService;
    private final UserService userService;

    @PostMapping("/score-correction")
    public ResponseEntity<ScoreCorrectionResponse> applyCorrection(
            @PathVariable Long eventId,
            @PathVariable Long gameId,
            @Valid @RequestBody ScoreCorrectionRequest request,
            Authentication authentication) {
        Long userId = userService.findByEmail(authentication.getName()).getId();
        ScoreCorrectionResponse response =
                scoreCorrectionService.applyCorrection(gameId, request, userId);
        return ResponseEntity.ok(response);
    }
}
