package com.dtached.team.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateDivisionRequest {

    @NotBlank(message = "Division name is required")
    private String name;

    private String nameFr;
}
