package com.dtached.dtached.dto;

import com.dtached.dtached.model.User;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO for admin user management. Excludes sensitive fields like
 * passwordHash, confirmationToken, tokenVersion, failedLoginAttempts, etc.
 */
@Data
@Builder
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

    public static AdminUserDTO from(User u) {
        return AdminUserDTO.builder()
                .id(u.getId())
                .email(u.getEmail())
                .firstName(u.getFirstName())
                .lastName(u.getLastName())
                .photoUrl(u.getPhotoUrl())
                .role(u.getRole() != null ? u.getRole().name() : null)
                .accountType(u.getAccountType() != null ? u.getAccountType().name() : null)
                .isActive(u.getIsActive())
                .emailConfirmed(u.getEmailConfirmed())
                .mustResetPassword(u.getMustResetPassword())
                .twoFactorEnabled(u.getTwoFactorEnabled())
                .userTag(u.getUserTag())
                .authProvider(u.getAuthProvider() != null ? u.getAuthProvider().name() : null)
                .createdAt(u.getCreatedAt())
                .deletedAt(u.getDeletedAt())
                .build();
    }
}
