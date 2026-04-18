package com.dtached.audit.api.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO for recent activity feed items on the admin dashboard.
 * Replaces the ad-hoc LinkedHashMap construction.
 */
@Data
@Builder
public class ActivityFeedItemDTO {
    private String type;
    private String name;
    private String email;
    private String role;
    private LocalDateTime createdAt;
}
