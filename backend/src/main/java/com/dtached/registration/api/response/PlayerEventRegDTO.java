package com.dtached.registration.api.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PlayerEventRegDTO {
    private Long id;
    private Long eventId;
    private String eventName;
    private Long userId;
    private String userName;
    private Long divisionId;
    private String divisionName;
    private Long packageId;
    private String packageName;
    private String status;
    private String jerseySize;
    private String shortsSize;
    private String teamName;
    private String category;
    private Boolean hasTeam;
    private String videoUrl;
    private String paymentStatus;
    private String registeredAt;
}
