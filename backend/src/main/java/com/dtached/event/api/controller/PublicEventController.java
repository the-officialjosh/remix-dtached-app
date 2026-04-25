package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicEventResponse;
import com.dtached.event.application.service.PublicEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, unauthenticated event page controller. Wave-2 D.1 — issue #742.
 * Permitted by {@code SecurityConfig} via {@code GET /api/public/**}.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class PublicEventController {

    private final PublicEventService service;

    @GetMapping("/{slug}")
    public PublicEventResponse getBySlug(@PathVariable String slug) {
        return service.getBySlug(slug);
    }
}
