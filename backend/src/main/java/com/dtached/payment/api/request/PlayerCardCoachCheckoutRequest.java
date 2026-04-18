package com.dtached.payment.api.request;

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
