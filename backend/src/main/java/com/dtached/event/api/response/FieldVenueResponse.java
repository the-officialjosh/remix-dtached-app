package com.dtached.event.api.response;

import com.dtached.event.domain.entity.FieldCondition;

import java.time.LocalDateTime;

/**
 * Admin response for a venue-scoped {@link com.dtached.event.domain.entity.Field}.
 * Mirrors the columns added by V123 plus the existing {@code surfaceType}
 * and {@code capacity} so the admin grid can display the full row.
 */
public record FieldVenueResponse(
        Long id,
        Long venueId,
        String name,
        Integer fieldNumber,
        FieldCondition fieldCondition,
        Integer weatherTempCelsius,
        Integer weatherHumidityPct,
        LocalDateTime lastConditionUpdateAt,
        Integer capacity,
        String surfaceType,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {}
