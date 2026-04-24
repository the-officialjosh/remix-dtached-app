package com.dtached.event.recap.api.controller;

import com.dtached.event.recap.api.request.UpdateRecapRequest;
import com.dtached.event.recap.api.response.EventRecapResponse;
import com.dtached.event.recap.application.service.EventRecapService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Admin editor endpoints for {@link com.dtached.event.recap.domain.entity.EventRecap}
 * — issue #808 / G.13.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminEventRecapController {

    private final EventRecapService service;

    @GetMapping("/events/{eventId}/recap")
    public ResponseEntity<EventRecapResponse> getDraft(@PathVariable Long eventId) {
        return service.findByEvent(eventId)
                .map(EventRecapResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/events/{eventId}/recap/generate")
    public ResponseEntity<EventRecapResponse> generate(@PathVariable Long eventId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(EventRecapResponse.from(service.generateDraft(eventId)));
    }

    @PutMapping("/recaps/{recapId}")
    public ResponseEntity<EventRecapResponse> update(
            @PathVariable Long recapId,
            @Valid @RequestBody UpdateRecapRequest request) {
        return ResponseEntity.ok(EventRecapResponse.from(service.update(recapId, request)));
    }

    @PostMapping("/recaps/{recapId}/publish")
    public ResponseEntity<EventRecapResponse> publish(@PathVariable Long recapId) {
        return ResponseEntity.ok(EventRecapResponse.from(service.publish(recapId)));
    }

    @PostMapping("/recaps/{recapId}/unpublish")
    public ResponseEntity<EventRecapResponse> unpublish(@PathVariable Long recapId) {
        return ResponseEntity.ok(EventRecapResponse.from(service.unpublish(recapId)));
    }

    @DeleteMapping("/recaps/{recapId}")
    public ResponseEntity<Void> delete(@PathVariable Long recapId) {
        service.softDelete(recapId);
        return ResponseEntity.noContent().build();
    }
}
