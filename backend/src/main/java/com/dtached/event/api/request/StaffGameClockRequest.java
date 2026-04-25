package com.dtached.event.api.request;

import com.dtached.event.domain.enums.ClockAction;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for {@code PATCH /api/staff/games/{id}/clock} (plan C.4 / #749).
 *
 * <p>{@link #clockSeconds} is only required for {@link ClockAction#SET};
 * for {@link ClockAction#START} and {@link ClockAction#PAUSE} it is optional
 * and ignored. For {@link ClockAction#RESET} the server resolves the target
 * value from the game's division period duration, so {@code clockSeconds}
 * should be omitted.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffGameClockRequest {

    @NotNull(message = "action is required")
    private ClockAction action;

    @Min(value = 0, message = "clockSeconds cannot be negative")
    @Max(value = 7200, message = "clockSeconds out of range")
    private Integer clockSeconds;
}
