package com.dtached.event.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

/**
 * Payload for POST /api/events/{id}/packages.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddPackageRequest {

    @NotBlank(message = "Package name is required")
    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String nameFr;

    @NotNull(message = "Price is required")
    @PositiveOrZero(message = "Price must be zero or a positive amount")
    private BigDecimal price;

    @Size(max = 2000)
    private String description;

    @Size(max = 2000)
    private String descriptionFr;

    @Size(max = 2000)
    private String includes;

    /** PLAYER or TEAM. Defaults to PLAYER when null. */
    @Pattern(regexp = "PLAYER|TEAM", message = "scope must be PLAYER or TEAM")
    private String scope;

    private Boolean isDefault;

    @PositiveOrZero(message = "Sort order must be zero or positive")
    private Integer sortOrder;
}
