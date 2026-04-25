package com.dtached.media.api.controller;

import com.dtached.media.api.response.PublicMediaPageResponse;
import com.dtached.media.application.service.PublicMediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public media galleries (G.4 / issue #796). Unauthenticated via
 * {@code SecurityConfig} rule {@code GET /api/public/**}.
 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicMediaController {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final PublicMediaService service;

    @GetMapping("/events/{slug}/media")
    public PublicMediaPageResponse getEventMedia(
            @PathVariable String slug,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getEventMedia(slug, pageable(page, size));
    }

    @GetMapping("/teams/{slug}/media")
    public PublicMediaPageResponse getTeamMedia(
            @PathVariable String slug,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getTeamMedia(slug, pageable(page, size));
    }

    @GetMapping("/players/{slug}/media")
    public PublicMediaPageResponse getPlayerMedia(
            @PathVariable String slug,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.getPlayerMedia(slug, pageable(page, size));
    }

    private static Pageable pageable(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "publishedAt"));
    }
}
