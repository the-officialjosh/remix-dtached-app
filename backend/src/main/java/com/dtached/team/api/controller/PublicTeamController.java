package com.dtached.team.api.controller;

import com.dtached.team.api.response.PublicTeamResponse;
import com.dtached.team.application.service.PublicTeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, unauthenticated team page controller. Wave-2 D.2 — issue #747.
 * Permitted by {@code SecurityConfig} via {@code GET /api/public/**}.
 */
@RestController
@RequestMapping("/api/public/teams")
@RequiredArgsConstructor
public class PublicTeamController {

    private final PublicTeamService service;

    @GetMapping("/{slug}")
    public PublicTeamResponse getBySlug(@PathVariable String slug) {
        return service.getBySlug(slug);
    }
}
