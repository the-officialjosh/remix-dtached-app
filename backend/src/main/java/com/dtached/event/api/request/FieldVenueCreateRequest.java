package com.dtached.event.api.request;

import com.dtached.event.domain.entity.FieldCondition;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Admin POST {@code /api/admin/fields}. A venue-scoped field; legacy
 * event-scoped fields use a different code path and are not affected.
 */
public record FieldVenueCreateRequest(
        @NotNull Long venueId,
        @NotBlank @Size(max = 100) String name,
        @Min(1) Integer fieldNumber,
        FieldCondition fieldCondition,
        @Positive Integer capacity,
        @Size(max = 50) String surfaceType) {}
