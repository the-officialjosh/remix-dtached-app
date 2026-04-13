package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReassignPlayerDivisionRequest {

    @NotNull(message = "divisionId is required")
    private Long divisionId;
}
