package com.dtached.sponsor.api.dto.response;

import com.dtached.sponsor.domain.enums.SponsorSlot;

/**
 * Public-surface DTO for sponsor placements returned by
 * {@code GET /api/public/events/{slug}/sponsors}.
 *
 * <p>Intentionally minimal: no {@code clickCount}, no timestamps, no
 * sponsor {@code description}. Only the fields a public event page needs
 * to render a clickable logo in a slot. The field set is deliberately
 * narrow so the public surface stays easy to audit for leaks.
 */
public record PublicSponsorResponse(
        Long placementId,
        String name,
        String logoUrl,
        String websiteUrl,
        SponsorSlot slot) {}
