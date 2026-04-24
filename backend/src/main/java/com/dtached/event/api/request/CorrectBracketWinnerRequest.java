package com.dtached.event.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for the admin bracket-node winner correction endpoint.
 *
 * <p>Issue #811 — Tournament v2 B.14.
 */
public record CorrectBracketWinnerRequest(
        @NotNull Long newWinnerTeamId,
        @Size(max = 500) String reason
) {}
