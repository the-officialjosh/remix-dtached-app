package com.dtached.team.api.response;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.*;
import com.dtached.team.domain.entity.Team;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeamOnboardingDTO {

    @NotBlank(message = "Team name is required")
    private String teamName;

    private String city;
    private String provinceState;

    @NotBlank(message = "Coach email is required")
    @Email(message = "Invalid email format")
    private String coachEmail;

    /** Coach full name — used to set firstName/lastName when creating new user account */
    private String coachName;
}
