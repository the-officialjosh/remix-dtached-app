package com.dtached.auth.api.response;

import lombok.*;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class AuthResponse {
    private String token;
    private String email;
    private String role;          // null if not yet selected
    private String firstName;
    private String lastName;
    private String photoUrl;
    private Long userId;
    private boolean emailConfirmed;
    private boolean needsRole;    // true if role hasn't been selected yet
    private boolean mustResetPassword; // true for admin-provisioned accounts on first login
    private String userTag;
    private boolean notifyTeamRequests;
    private boolean notifyMatchUpdates;
    private boolean notifyEventEligibility;
    private boolean notifyRosterLocks;
    private boolean requires2fa;       // true if login needs TOTP code before issuing JWT
    private String pendingAuthToken;   // short-lived purpose=pending_auth JWT for step-up 2FA
    private boolean twoFactorEnabled;  // whether user has 2FA set up
    private String refreshToken;       // refresh token for silent JWT renewal
    private String accountType;        // PLAYER or COACH — null if not yet chosen
    private String createdAt;          // ISO-8601 timestamp of account creation
    private boolean oauthLinked;       // true if the user has a Google (or other OAuth) account linked
}
