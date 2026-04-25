package com.dtached.event.api.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for the admin standings-seed override endpoint.
 *
 * <p>Issue #753 — Tournament v2 B.6.
 */
public record OverrideSeedRequest(
        @NotNull @Min(1) Integer newSeed,
        @Size(max = 500) String reason
) {}
