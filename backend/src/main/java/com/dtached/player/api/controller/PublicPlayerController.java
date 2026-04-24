package com.dtached.player.api.controller;

import com.dtached.player.api.response.PublicPlayerResponse;
import com.dtached.player.application.service.PublicPlayerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, read-only player surface for the unauthenticated scouting page at
 * {@code /players/{scoutingSlug}}. Permitted via the {@code /api/public/**}
 * entry in {@code SecurityConfig}. Privacy-gated fields are masked inside
 * {@link PublicPlayerService} via {@code PublicDtoFilter}.
 *
 * <p>Tournament v2 D.3, issue #751.
 */
@RestController
@RequestMapping("/api/public/players")
@RequiredArgsConstructor
public class PublicPlayerController {

    private final PublicPlayerService service;

    @GetMapping("/{slug}")
    public PublicPlayerResponse getBySlug(@PathVariable String slug) {
        return service.getBySlug(slug);
    }
}
