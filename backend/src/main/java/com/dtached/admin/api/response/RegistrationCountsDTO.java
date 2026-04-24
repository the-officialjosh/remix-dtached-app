package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Registration counts broken down by event/division (K.2, issue #815).
 */
@Data
@Builder
public class RegistrationCountsDTO {
    private long total;
    private List<EventBucket> byEvent;

    @Data
    @Builder
    public static class EventBucket {
        private Long eventId;
        private String eventName;
        private long count;
        private List<DivisionBucket> byDivision;
    }

    @Data
    @Builder
    public static class DivisionBucket {
        private Long divisionId;
        private String divisionName;
        private long count;
    }
}
