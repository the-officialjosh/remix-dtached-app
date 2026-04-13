package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlayerCardCoachCheckoutRequest {

    @NotNull(message = "playerId is required")
    private Long playerId;
}
