package com.dtached.dtached.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminTeamUpsertRequest {
    private String name;
    private String type;
    private String division;
    private String city;
    private String provinceState;
    private String bio;
}
