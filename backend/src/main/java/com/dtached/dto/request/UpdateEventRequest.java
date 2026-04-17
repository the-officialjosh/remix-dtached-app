package com.dtached.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

/**
 * Partial-update payload for PUT /api/events/{id}.
 * All fields are optional — only non-null values are applied.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEventRequest {

    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String nameFr;

    @Size(max = 5000)
    private String description;

    @Size(max = 5000)
    private String descriptionFr;

    @Size(max = 255)
    private String location;

    @Size(max = 255)
    private String address;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String provinceState;

    private LocalDate startDate;

    private LocalDate endDate;

    /** Nullable — passing null clears the deadline. */
    private LocalDate registrationDeadline;

    @Size(max = 50)
    @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9v ]*", message = "format must contain only letters, digits, and spaces")
    private String format;

    @Pattern(regexp = "DRAFT|PUBLISHED|CANCELLED|ARCHIVED", message = "status must be DRAFT, PUBLISHED, CANCELLED, or ARCHIVED")
    private String status;

    @Pattern(regexp = "TOURNAMENT|CAMP|LEAGUE", message = "eventType must be TOURNAMENT, CAMP, or LEAGUE")
    private String eventType;

    @Positive(message = "Max teams must be a positive number")
    private Integer maxTeams;

    @Size(max = 1000)
    private String bannerUrl;

    @Size(max = 255)
    private String requiredFields;
}
