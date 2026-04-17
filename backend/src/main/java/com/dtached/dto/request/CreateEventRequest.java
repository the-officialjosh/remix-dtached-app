package com.dtached.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEventRequest {

    @NotBlank(message = "Event name is required")
    @Size(max = 255, message = "Event name must not exceed 255 characters")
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

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    private LocalDate registrationDeadline;

    @Size(max = 50)
    private String format;

    @Size(max = 50)
    private String status;

    @Size(max = 50)
    private String eventType;

    @Positive(message = "Max teams must be a positive number")
    private Integer maxTeams;

    @Size(max = 1000)
    private String bannerUrl;

    @Size(max = 255)
    private String requiredFields;
}
