package com.dtached.player.api.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmJerseyRequest {

    @NotNull(message = "playerId is required")
    private Long playerId;
}
