package com.dtached.sponsor.api.controller;

import com.dtached.sponsor.api.dto.response.PublicSponsorResponse;
import com.dtached.sponsor.application.service.SponsorPlacementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public read endpoint for sponsor placements on an event page. No auth —
 * published events are public. Wave-4 leak tests enforce that
 * {@link PublicSponsorResponse} cannot expose anything on
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter#NEVER_PUBLIC_FIELDS}.
 *
 * <p>This DTO has no player-PII fields that
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter} could mask —
 * sponsor data is by its nature a public surface. The response is shaped
 * minimally (no click counts, no timestamps, no description) so there's
 * nothing for the filter to strip at emit time.
 *
 * <p>Active-date window filtering is deferred to J.6 (#866); click tracking
 * lives in J.7 (#857). J.3 returns every non-tombstoned placement.
 */
@RestController
@RequestMapping("/api/public/events")
@RequiredArgsConstructor
public class PublicEventSponsorController {

    private final SponsorPlacementService placementService;

    @GetMapping("/{slug}/sponsors")
    public ResponseEntity<List<PublicSponsorResponse>> bySlug(@PathVariable String slug) {
        return ResponseEntity.ok(placementService.listPublicByEventSlug(slug));
    }
}
