package com.dtached.event.api.request;

import com.dtached.event.domain.enums.BracketType;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request body for the admin "generate bracket from standings" endpoint.
 *
 * <p>When {@code seededTeamIds} is {@code null} or empty, the orchestrator
 * derives seeds from the current standings (ordered by the {@code seed}
 * column). Passing an explicit list overrides standings ordering — useful
 * after a manual seed override that hasn't been re-computed yet.
 *
 * <p>Issue #774 — Tournament v2 B.11.
 */
public record GenerateBracketFromStandingsRequest(
        @NotNull BracketType bracketType,
        List<Long> seededTeamIds
) {}
