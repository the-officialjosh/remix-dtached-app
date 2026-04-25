package com.dtached.sponsor.api.dto.request;

import com.dtached.sponsor.domain.enums.SponsorSlot;

import java.time.LocalDateTime;

/**
 * Admin request body for {@code PUT /api/admin/sponsor-placements/{id}}.
 *
 * <p>All fields are nullable — the MapStruct mapper applies updates with
 * {@code NullValuePropertyMappingStrategy.IGNORE} so omitted fields leave
 * the existing value intact. To clear {@code activeFrom} / {@code activeTo},
 * callers must fetch+PUT with an explicit null plus a sentinel not supported
 * here — J.3 accepts partial updates only.
 */
public record SponsorPlacementUpdateRequest(
        Long sponsorId,
        Long eventId,
        SponsorSlot slot,
        LocalDateTime activeFrom,
        LocalDateTime activeTo) {}
