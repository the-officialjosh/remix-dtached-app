package com.dtached.dtached.dto.request;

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
