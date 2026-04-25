package com.dtached.checkin.api.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssueQrRequest {

    @NotNull(message = "registrationId is required")
    private Long registrationId;
}
