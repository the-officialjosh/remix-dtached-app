package com.dtached.sponsor.api.dto.response;

import java.time.LocalDateTime;

/**
 * Admin response body for sponsor endpoints. Intentionally omits
 * {@code deletedAt} — soft-deleted rows never leave the backend.
 */
public record SponsorResponse(
        Long id,
        String name,
        String logoUrl,
        String websiteUrl,
        String description,
        Boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
