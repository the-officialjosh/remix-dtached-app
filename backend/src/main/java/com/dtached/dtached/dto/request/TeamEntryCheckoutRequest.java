package com.dtached.dtached.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeamEntryCheckoutRequest {

    @NotNull(message = "teamId is required")
    private Long teamId;

    private Long eventRegistrationId;
}
