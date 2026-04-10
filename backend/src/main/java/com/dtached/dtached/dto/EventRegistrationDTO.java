package com.dtached.dtached.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class EventRegistrationDTO {
    private Long id;
    private Long eventId;
    private String eventName;
    private Long divisionId;
    private String divisionName;
    private Long teamId;
    private String teamName;
    private String status;
    private Boolean rosterLocked;
    private Integer purchasedSlots;
    private Integer paidSlots;
    private BigDecimal entryFee;
    private Long packageId;
    private String packageName;
    private BigDecimal packagePrice;
    private String paymentStatus;
    private String notes;
    private String registeredAt;
    private List<Long> assignedPlayers;
    private List<Long> coveredPlayers;
}
