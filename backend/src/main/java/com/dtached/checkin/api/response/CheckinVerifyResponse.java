package com.dtached.checkin.api.response;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class CheckinVerifyResponse {
    Long qrId;
    Long registrationId;
    LocalDateTime issuedAt;
    LocalDateTime expiresAt;
    boolean alreadyRedeemed;
    LocalDateTime redeemedAt;
}
