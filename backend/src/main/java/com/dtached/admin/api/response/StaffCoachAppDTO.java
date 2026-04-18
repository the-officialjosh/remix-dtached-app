package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class StaffCoachAppDTO {
    private Long id;
    private String fullName;
    private String email;
    private String teamName;
    private String status;
    private LocalDateTime createdAt;
}
