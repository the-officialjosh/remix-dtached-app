package com.dtached.dtached.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeamOnboardingDTO {

    private String teamName;
    private String city;
    private String provinceState;
    private String coachEmail;
}
