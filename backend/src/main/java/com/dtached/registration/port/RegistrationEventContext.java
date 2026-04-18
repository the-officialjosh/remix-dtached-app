package com.dtached.registration.port;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;

/**
 * Flattened snapshot of the Event-domain data needed to create or validate a
 * registration. Passed back from {@link RegistrationEventContextPort} so that
 * the registration handlers never touch Event-side repositories directly.
 *
 * <p>All three fields are optional at the port level — callers must handle
 * {@code null} (e.g. {@code division} and {@code selectedPackage} are both
 * legitimately absent when the intent omits them).
 *
 * @param event           the target {@link TournamentEvent} (never {@code null})
 * @param division        the chosen {@link EventDivision}, or {@code null}
 * @param selectedPackage the chosen {@link EventPackage}, or {@code null}
 */
public record RegistrationEventContext(
        TournamentEvent event,
        EventDivision division,
        EventPackage selectedPackage) {
}
