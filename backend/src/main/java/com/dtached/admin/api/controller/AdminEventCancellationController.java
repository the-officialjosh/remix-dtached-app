package com.dtached.admin.api.controller;

import com.dtached.admin.application.service.AdminEventCancellationService;
import com.dtached.admin.application.service.AdminEventCancellationService.EventCancellationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only endpoint: cancel an event and cascade-refund its completed
 * payments in one operation. See issue #874.
 */
@RestController
@RequestMapping("/api/admin/events")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEventCancellationController {

    private final AdminEventCancellationService adminEventCancellationService;

    @PostMapping("/{eventId}/cancel")
    public ResponseEntity<EventCancellationResult> cancel(
            Authentication auth,
            @PathVariable Long eventId
    ) {
        return ResponseEntity.ok(
                adminEventCancellationService.cancelEventAndRefund(eventId, auth.getName()));
    }
}
