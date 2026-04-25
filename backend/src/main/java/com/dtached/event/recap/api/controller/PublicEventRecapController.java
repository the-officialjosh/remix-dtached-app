package com.dtached.event.recap.api.controller;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.recap.api.response.EventRecapResponse;
import com.dtached.event.recap.application.service.EventRecapService;
import com.dtached.event.recap.domain.entity.EventRecap;
import com.dtached.event.recap.domain.entity.RecapStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, unauthenticated read for the event recap page — issue #810 / G.14.
 * Returns 404 unless a PUBLISHED recap exists so draft content never leaks.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class PublicEventRecapController {

    private final EventRepository eventRepository;
    private final EventRecapService recapService;

    @GetMapping("/{slug}/recap")
    public ResponseEntity<EventRecapResponse> getRecap(@PathVariable String slug) {
        TournamentEvent event = eventRepository.findBySlug(slug).orElse(null);
        if (event == null) return ResponseEntity.notFound().build();

        EventRecap recap = recapService.findByEvent(event.getId()).orElse(null);
        if (recap == null || recap.getStatus() != RecapStatus.PUBLISHED) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(EventRecapResponse.from(recap));
    }
}
