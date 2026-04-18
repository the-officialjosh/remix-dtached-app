package com.dtached.event.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Payload for POST /api/events/{id}/fields.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddFieldRequest {

    @NotBlank(message = "Field name is required")
    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String location;

    @Positive(message = "Capacity must be a positive number")
    private Integer capacity;

    /** Defaults to GRASS when null. */
    @Pattern(regexp = "GRASS|TURF|INDOOR|SYNTHETIC", message = "surfaceType must be GRASS, TURF, INDOOR, or SYNTHETIC")
    private String surfaceType;
}
