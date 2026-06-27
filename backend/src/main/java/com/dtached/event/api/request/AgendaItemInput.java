package com.dtached.event.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One agenda row in a {@link SetAgendaRequest}. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgendaItemInput {

    /** ISO local date-time, e.g. {@code "2026-06-27T13:00"}. */
    @NotNull(message = "startTime is required")
    private String startTime;

    @NotBlank(message = "label is required")
    @Size(max = 200)
    private String label;

    @Size(max = 200)
    private String labelFr;

    @Size(max = 200)
    private String location;

    private Integer sortOrder;
}
