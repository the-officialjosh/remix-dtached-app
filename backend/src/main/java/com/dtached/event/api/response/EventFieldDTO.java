package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class EventFieldDTO {
    private Long id;
    private String name;
    private String location;
    private Double gpsLat;
    private Double gpsLng;
    private Integer capacity;
    private String surfaceType;
    private String status;
}
