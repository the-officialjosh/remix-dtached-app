package com.dtached.dtached.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class StaffPlayerDTO {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String position;
    private Integer number;
    private Boolean isVerified;
    private String team;
    private String photoUrl;
}
