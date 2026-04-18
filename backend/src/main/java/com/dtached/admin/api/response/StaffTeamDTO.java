package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class StaffTeamDTO {
    private Long id;
    private String name;
    private String abbreviation;
    private String status;
    private int playerCount;
    private String logoUrl;
}
