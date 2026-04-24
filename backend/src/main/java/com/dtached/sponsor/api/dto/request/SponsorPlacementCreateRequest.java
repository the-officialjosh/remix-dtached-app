package com.dtached.sponsor.api.dto.request;

import com.dtached.sponsor.domain.enums.SponsorSlot;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Admin request body for {@code POST /api/admin/sponsor-placements}.
 *
 * <p>Binds an existing {@link com.dtached.sponsor.domain.entity.Sponsor} to a
 * {@link com.dtached.event.domain.entity.TournamentEvent} in a specific
 * {@link SponsorSlot}. The optional {@code activeFrom} / {@code activeTo}
 * window is stored as-is; the public endpoint intentionally does not filter
 * by date in J.3 — that gate lands in J.6.
 */
public record SponsorPlacementCreateRequest(
        @NotNull Long sponsorId,
        @NotNull Long eventId,
        @NotNull SponsorSlot slot,
        LocalDateTime activeFrom,
        LocalDateTime activeTo) {}
