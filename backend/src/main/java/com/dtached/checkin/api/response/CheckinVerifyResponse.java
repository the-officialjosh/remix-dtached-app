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
    /** Non-null when the verify attempt failed for a reason other than signature/expiry. */
    String reason;
    /** {@code false} when the token was revoked or otherwise rejected post-signature. */
    @lombok.Builder.Default
    Boolean valid = Boolean.TRUE;
}
