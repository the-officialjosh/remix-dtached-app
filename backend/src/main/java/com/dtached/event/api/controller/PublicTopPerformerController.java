package com.dtached.event.api.controller;

import com.dtached.event.api.response.TopPerformerDTO;
import com.dtached.event.application.service.TopPerformerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Public union of statistical leaders + manually granted awards for an event,
 * surfaced at {@code GET /api/public/events/{id}/top-performers?limit=N}
 * (E.12 / #862).
 *
 * <p>5-minute Cache-Control like the rest of the public read surface.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class PublicTopPerformerController {

    private final TopPerformerService topPerformerService;

    @GetMapping("/{eventId:\\d+}/top-performers")
    public ResponseEntity<List<TopPerformerDTO>> topPerformers(
            @PathVariable Long eventId,
            @RequestParam(value = "limit", defaultValue = "20") int limit) {
        List<TopPerformerDTO> body = topPerformerService.topPerformers(eventId, limit);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePublic())
                .body(body);
    }
}
