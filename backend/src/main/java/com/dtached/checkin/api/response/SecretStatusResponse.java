package com.dtached.checkin.api.response;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.List;

@Value
@Builder
public class SecretStatusResponse {
    String activeLabel;
    List<DeprecatedSecretDTO> deprecatedSecrets;
    int gracePeriodMinutes;

    @Value
    @Builder
    public static class DeprecatedSecretDTO {
        String label;
        LocalDateTime deprecatedAt;
    }
}
