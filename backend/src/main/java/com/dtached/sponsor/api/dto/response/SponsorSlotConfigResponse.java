package com.dtached.sponsor.api.dto.response;

import com.dtached.sponsor.domain.enums.SponsorSlot;

/**
 * Per-slot configuration row response shape — one row per
 * {@link SponsorSlot}. Surfaces only the slot label and current cap; the
 * id and timestamps stay backend-only since the client always addresses a
 * config row by its slot enum.
 */
public record SponsorSlotConfigResponse(
        SponsorSlot slot,
        int maxPlacements) {}
