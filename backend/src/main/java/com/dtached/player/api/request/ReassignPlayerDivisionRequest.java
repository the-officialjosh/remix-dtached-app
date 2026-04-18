package com.dtached.player.api.request;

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
