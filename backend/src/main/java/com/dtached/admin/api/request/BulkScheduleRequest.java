package com.dtached.admin.api.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkScheduleRequest {

    @NotNull(message = "eventId is required")
    private Long eventId;

    /** Optional default duration applied to rows that don't supply one. Defaults to 60 if null. */
    private Integer defaultDurationMinutes;

    @NotEmpty(message = "games list must not be empty")
    @Valid
    private List<ScheduleSlotInput> games;
}
