package com.dtached.dtached.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class StaffRecentUserDTO {
    private String name;
    private String email;
    private String role;
    private LocalDateTime createdAt;
}
