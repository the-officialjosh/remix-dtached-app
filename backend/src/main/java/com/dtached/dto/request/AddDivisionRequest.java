package com.dtached.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Payload for POST /api/events/{id}/divisions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddDivisionRequest {

    @NotBlank(message = "Division name is required")
    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String nameFr;

    @Size(max = 100)
    private String ageGroup;

    @Positive(message = "Max teams must be a positive number")
    private Integer maxTeams;

    @Size(max = 50)
    private String format;
}
