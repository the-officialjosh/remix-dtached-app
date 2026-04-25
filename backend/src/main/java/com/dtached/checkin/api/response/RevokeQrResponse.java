package com.dtached.checkin.api.response;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class RevokeQrResponse {
    boolean revoked;
    Long qrId;
    LocalDateTime revokedAt;
}
