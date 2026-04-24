package com.dtached.checkin.api.response;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class RotateSecretResponse {
    String newLabel;
    String deprecatedLabel;
    int gracePeriodMinutes;
}
