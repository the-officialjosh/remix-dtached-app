package com.dtached.dtached.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OnboardingResultDTO {

    private Long teamId;
    private String teamName;
    private String teamTag;
    private String divisionInviteCode;

    private String coachEmail;
    private String coachTempPassword;
}
