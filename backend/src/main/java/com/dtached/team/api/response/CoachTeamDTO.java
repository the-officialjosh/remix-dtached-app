package com.dtached.team.api.response;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoachTeamDTO {
    private Long id;
    private String name;
    private String teamTag;
    private String city;
    private String logoUrl;
    private String role;
}
