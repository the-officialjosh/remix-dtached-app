package com.dtached.model;

import com.dtached.model.enums.AuthProvider;
import com.dtached.model.enums.UserRole;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@SQLRestriction("deleted_at IS NULL")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @JsonIgnore
    @Column(name = "password_hash")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false)
    @Builder.Default
    private AuthProvider authProvider = AuthProvider.LOCAL;

    @Column(name = "provider_id")
    private String providerId;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "photo_url")
    private String photoUrl;

    @Enumerated(EnumType.STRING)
    @Column
    private UserRole role;  // Nullable — set after first login

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type")
    private com.dtached.model.enums.AccountType accountType;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "email_confirmed", nullable = false)
    @Builder.Default
    private Boolean emailConfirmed = false;

    @JsonIgnore
    @Column(name = "confirmation_token")
    private String confirmationToken;

    @JsonIgnore
    @Column(name = "confirmation_expires_at")
    private LocalDateTime confirmationExpiresAt;

    @JsonIgnore
    @Column(name = "password_reset_token")
    private String passwordResetToken;

    @JsonIgnore
    @Column(name = "password_reset_expires_at")
    private LocalDateTime passwordResetExpiresAt;

    @Column(name = "must_reset_password", nullable = false)
    @Builder.Default
    private Boolean mustResetPassword = false;

    @Column(name = "notify_team_requests", nullable = false)
    @Builder.Default
    private Boolean notifyTeamRequests = true;

    @Column(name = "notify_match_updates", nullable = false)
    @Builder.Default
    private Boolean notifyMatchUpdates = true;

    @Column(name = "notify_event_eligibility", nullable = false)
    @Builder.Default
    private Boolean notifyEventEligibility = true;

    @Column(name = "notify_roster_locks", nullable = false)
    @Builder.Default
    private Boolean notifyRosterLocks = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(name = "user_tag", unique = true)
    private String userTag;

    @JsonIgnore
    @Column(name = "totp_secret")
    private String totpSecret;

    @Column(name = "two_factor_enabled", nullable = false)
    @Builder.Default
    private Boolean twoFactorEnabled = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "failed_login_attempts", nullable = false)
    @Builder.Default
    private Integer failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private Integer tokenVersion = 0;

    /**
     * Per-user TOTP failure counter (#357).
     *
     * <p>Incremented every time {@link com.dtached.auth.facade.validator.TotpValidator}
     * rejects a 6-digit code, reset on successful verification. Survives across
     * IPs so a distributed brute-force attempt trips the threshold even when the
     * per-IP RateLimitFilter would not. When the count reaches the threshold
     * (see {@code TotpValidator#MAX_TOTP_FAILURES}) the validator returns
     * {@code INVALID_PENDING_AUTH_TOKEN} — the pending-auth token is effectively
     * invalidated and the user must start over with password + TOTP.
     */
    @Column(name = "totp_failure_count", nullable = false)
    @Builder.Default
    private Integer totpFailureCount = 0;
}
