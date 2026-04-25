package com.dtached.event.api.request;

import com.dtached.event.domain.entity.FieldCondition;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * PATCH {@code /api/admin/fields/bulk}. Applies one
 * {@link FieldCondition condition} (and optional weather snapshot) to many
 * fields atomically — typical use case is "post-rain check": staff walk
 * the venue and mark every wet field at once.
 */
public record FieldBulkConditionUpdateRequest(
        @NotEmpty List<Long> fieldIds,
        @NotNull FieldCondition condition,
        Integer weatherTempCelsius,
        Integer weatherHumidityPct,
        @Size(max = 500) String reason) {}
