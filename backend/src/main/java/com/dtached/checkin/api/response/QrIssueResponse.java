package com.dtached.checkin.api.response;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class QrIssueResponse {
    Long qrId;
    String token;
    LocalDateTime issuedAt;
    LocalDateTime expiresAt;
}
