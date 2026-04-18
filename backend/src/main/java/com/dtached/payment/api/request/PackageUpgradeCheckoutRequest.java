package com.dtached.payment.api.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PackageUpgradeCheckoutRequest {

    @NotNull(message = "teamId is required")
    private Long teamId;

    @NotNull(message = "eventRegistrationId is required")
    private Long eventRegistrationId;

    @NotNull(message = "newPackageId is required")
    private Long newPackageId;
}
