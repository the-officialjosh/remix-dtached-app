package com.dtached.event.api.response;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Admin response for a {@link com.dtached.event.domain.entity.Venue},
 * with denormalised {@code fieldCount} so the listing UI does not need
 * a per-row child query.
 */
public record VenueResponse(
        Long id,
        String name,
        String location,
        Integer capacity,
        Map<String, Boolean> amenities,
        long fieldCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
