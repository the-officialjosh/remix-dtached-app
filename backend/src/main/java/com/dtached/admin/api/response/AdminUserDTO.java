package com.dtached.admin.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;

/**
 * DTO for admin user management. Excludes sensitive fields like
 * passwordHash, confirmationToken, tokenVersion, failedLoginAttempts, etc.
 *
 * <p>Mapping is handled by {@link com.dtached.auth.infrastructure.mapper.UserMapper} — the
 * legacy {@code AdminUserDTO.from(User)} static factory was removed in
 * #196 in favor of the MapStruct-everywhere convention.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserDTO {
    private Long id;
    private String email;
    private String firstName;
    private String lastName;
    private String photoUrl;
    private String role;
    private String accountType;
    private Boolean isActive;
    private Boolean emailConfirmed;
    private Boolean mustResetPassword;
    private Boolean twoFactorEnabled;
    private String userTag;
    private String authProvider;
    private LocalDateTime createdAt;
    private LocalDateTime deletedAt;
    private LocalDateTime lastActiveAt;
}
