package com.dtached.event.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/** Wire shape for an agenda item (admin editor + read-back). */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AgendaItemDTO {
    Long id;
    LocalDateTime startTime;
    String label;
    String labelFr;
    String location;
    Integer sortOrder;
}
