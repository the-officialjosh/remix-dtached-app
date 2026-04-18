package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class AdminUserDetailDTO {
    private Long id;
    private String email;
    private String firstName;
    private String lastName;
    private String role;
    private Boolean isActive;
    private Boolean emailConfirmed;
    private Boolean mustResetPassword;
    private String userTag;
    private String photoUrl;
    private LocalDateTime createdAt;
    private List<TeamMembershipDTO> teamMemberships;
    private PlayerProfileDTO playerProfile;

    @Data
    @Builder
    public static class TeamMembershipDTO {
        private Long teamId;
        private String teamName;
        private String role;
    }

    @Data
    @Builder
    public static class PlayerProfileDTO {
        private Long playerId;
        private String position;
        private String status;
        private Boolean isVerified;
        private String teamName;
    }
}
