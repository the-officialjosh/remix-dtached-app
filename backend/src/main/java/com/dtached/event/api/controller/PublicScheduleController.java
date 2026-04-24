package com.dtached.event.api.controller;

import com.dtached.event.api.response.PublicScheduleResponse;
import com.dtached.event.application.service.PublicScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public schedule read surface. Routes under {@code /api/public/**} are
 * permitted without auth in {@code SecurityConfig}. Vetted against
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}: the response
 * never emits a player row (team / field / division / scoreboard only) so no
 * PII masking is required at this layer.
 *
 * <p>Issue #726 — Tournament v2 A.4.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class PublicScheduleController {

    private final PublicScheduleService publicScheduleService;

    @GetMapping("/{id}/schedule")
    public PublicScheduleResponse getSchedule(@PathVariable Long id) {
        return publicScheduleService.getSchedule(id);
    }
}
