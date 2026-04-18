package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class EventPackageDTO {
    private Long id;
    private Long eventId;
    private String name;
    private String nameFr;
    private BigDecimal price;
    private String description;
    private String descriptionFr;
    private String includes;
    private String scope;
    private Boolean isDefault;
    private Integer sortOrder;
}
