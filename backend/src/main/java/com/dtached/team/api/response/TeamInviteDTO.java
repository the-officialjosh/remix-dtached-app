package com.dtached.team.api.response;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeamInviteDTO {
    private Long id;
    private String inviteCode;
    private Long teamId;
    private String teamName;
    private String email;
    private String status;
    private String targetAccountType;
    private String targetRole;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private Integer maxUses;
    private Integer useCount;
}
