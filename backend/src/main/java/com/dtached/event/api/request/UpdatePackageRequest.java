package com.dtached.event.api.request;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

/**
 * Partial-update payload for PUT /api/events/packages/{packageId}.
 * All fields are optional — only non-null values are applied.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePackageRequest {

    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String nameFr;

    @PositiveOrZero(message = "Price must be zero or a positive amount")
    private BigDecimal price;

    @Size(max = 2000)
    private String description;

    @Size(max = 2000)
    private String descriptionFr;

    @Size(max = 2000)
    private String includes;

    private Boolean isDefault;

    @PositiveOrZero(message = "Sort order must be zero or positive")
    private Integer sortOrder;
}
