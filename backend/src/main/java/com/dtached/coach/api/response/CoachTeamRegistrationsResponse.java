package com.dtached.coach.api.response;

import com.dtached.registration.domain.value.RegistrationView;

import java.util.List;

/**
 * Coach-scoped team registration view with aggregate payment summary.
 * Returned by {@code GET /api/my/coach/teams/{teamId}/registrations}.
 *
 * <p>{@link #registrations} reflect any {@code paymentStatus} query filter
 * applied by the controller; {@link #summary} always counts the full set
 * so the UI can render the whole-team totals regardless of the active filter.
 *
 * <p>Issue #846.
 */
public record CoachTeamRegistrationsResponse(
        List<RegistrationView.TeamView> registrations,
        Summary summary
) {
    public record Summary(
            int total,
            int paid,
            int pending,
            int failed,
            int refunded
    ) {}
}
