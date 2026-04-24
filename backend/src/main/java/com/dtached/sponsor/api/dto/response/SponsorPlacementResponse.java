package com.dtached.sponsor.api.dto.response;

import com.dtached.sponsor.domain.enums.SponsorSlot;

import java.time.LocalDateTime;

/**
 * Admin response body for sponsor placement endpoints.
 *
 * <p>Flattens the sponsor relation onto the placement row so admin UI can
 * render name + logo without a second fetch. Intentionally omits
 * {@code deletedAt} — soft-deleted rows never leave the backend.
 */
public record SponsorPlacementResponse(
        Long id,
        Long eventId,
        Long sponsorId,
        String sponsorName,
        String sponsorLogoUrl,
        String sponsorWebsiteUrl,
        SponsorSlot slot,
        LocalDateTime activeFrom,
        LocalDateTime activeTo,
        Long clickCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
