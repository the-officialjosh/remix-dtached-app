package com.dtached.dtached.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPlayerUpsertRequest {
    private String firstName;
    private String lastName;
    private String position;
    private Integer jerseyNumber;
    private Long teamId;
    private String dob;
    private String gender;
}
