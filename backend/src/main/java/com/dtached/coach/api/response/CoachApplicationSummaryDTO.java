package com.dtached.coach.api.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CoachApplicationSummaryDTO {
    private Long id;
    private String status;
    private String teamName;
    private String adminNotes;
    private String createdAt;
}
