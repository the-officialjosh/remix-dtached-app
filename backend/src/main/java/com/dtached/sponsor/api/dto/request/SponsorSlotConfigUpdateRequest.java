package com.dtached.sponsor.api.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * PATCH body for updating the {@code max_placements} cap on a
 * {@link com.dtached.sponsor.domain.entity.SponsorSlotConfig}. Bounds
 * mirror the DB-level CHECK constraint set in V120.
 */
public record SponsorSlotConfigUpdateRequest(
        @NotNull
        @Min(1)
        @Max(100)
        Integer maxPlacements) {}
