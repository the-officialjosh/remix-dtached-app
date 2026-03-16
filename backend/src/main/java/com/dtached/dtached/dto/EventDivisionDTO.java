package com.dtached.dtached.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class EventDivisionDTO {
    private Long id;
    private Long eventId;
    private String name;
    private String nameFr;
    private String ageGroup;
    private Integer maxTeams;
    private String format;
}
