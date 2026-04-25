package com.dtached.event.api.request;

import com.dtached.event.domain.entity.FieldCondition;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Admin PATCH {@code /api/admin/fields/{id}}. All fields optional.
 * {@code venueId} omitted (rebinding a field to another venue is out
 * of scope for A.8 — we deferred move semantics).
 */
public record FieldVenueUpdateRequest(
        @Size(max = 100) String name,
        @Min(1) Integer fieldNumber,
        FieldCondition fieldCondition,
        @Positive Integer capacity,
        @Size(max = 50) String surfaceType,
        Integer weatherTempCelsius,
        Integer weatherHumidityPct) {}
