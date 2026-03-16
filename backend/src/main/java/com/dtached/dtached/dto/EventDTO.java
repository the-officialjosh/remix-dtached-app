package com.dtached.dtached.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class EventDTO {
    private Long id;
    private String name;
    private String nameFr;
    private String description;
    private String descriptionFr;
    private String location;
    private String address;
    private String city;
    private String provinceState;
    private String startDate;
    private String endDate;
    private String registrationDeadline;
    private String format;
    private String status;
    private String eventType;
    private Integer maxTeams;
    private BigDecimal entryFee;
    private String bannerUrl;
    private String requiredFields;
    private String createdAt;
}
