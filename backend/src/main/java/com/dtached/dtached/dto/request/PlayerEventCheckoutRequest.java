package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlayerEventCheckoutRequest {

    @NotNull(message = "eventRegistrationId is required")
    private Long eventRegistrationId;
}
