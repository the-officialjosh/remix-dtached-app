package com.dtached.admin.api.response;

import lombok.Builder;
import lombok.Data;

/**
 * Roster completion widget (K.4, issue #828).
 *
 * <p>{@code slotsFilled} counts non-null, non-deleted
 * {@code EventRegistrationPlayer} rows against {@code purchasedSlots}
 * summed across all registrations. {@code teamsRosterComplete} counts
 * registrations where {@code rosterLocked = true}.
 */
@Data
@Builder
public class RosterCompletionDTO {
    private long totalRegistrations;
    private long totalSlotsPurchased;
    private long totalSlotsFilled;
    private long teamsRosterComplete;
    private double completionRatio;
}
