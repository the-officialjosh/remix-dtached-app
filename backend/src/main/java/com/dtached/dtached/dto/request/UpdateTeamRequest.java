package com.dtached.dtached.dto.request;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateTeamRequest {

    private String name;
    private String bio;
    private String city;
    private String provinceState;
    private String logoUrl;
}
