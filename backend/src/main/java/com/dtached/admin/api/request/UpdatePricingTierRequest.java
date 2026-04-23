package com.dtached.admin.api.request;

import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/pricing-tiers/{id}}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} body; all three fields
 * remain optional because the handler applies partial updates (legacy
 * behaviour). Typed fields close a type-cast footgun where the old code
 * did {@code ((Number) fields.get("priceCents")).intValue()} and could
 * throw ClassCastException on malformed input.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdatePricingTierRequest {

    @PositiveOrZero(message = "priceCents must be zero or positive")
    private Integer priceCents;

    private String description;

    private Boolean isActive;
}
