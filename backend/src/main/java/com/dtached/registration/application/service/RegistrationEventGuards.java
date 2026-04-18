package com.dtached.registration.application.service;

import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;

import java.time.LocalDate;

/**
 * Validation helpers shared by both {@link TeamRegistrationHandler} and
 * {@link IndividualRegistrationHandler}.
 *
 * <p>Previously duplicated across two {@code EventRegistrationService} methods
 * (with one missing the deadline check on team, depending on code-path).
 * Consolidated here so future rules (waitlists, phased registration) live in one place.
 */
final class RegistrationEventGuards {

    static final String SCOPE_TEAM = "TEAM";
    static final String SCOPE_PLAYER = "PLAYER";

    private RegistrationEventGuards() {}

    /**
     * Assert the event is currently accepting registrations.
     *
     * @param event           the target event
     * @param currentCount    current registration count (for capacity check); pass 0 to skip
     * @throws IllegalStateException if the event is not published, past its deadline, or full
     */
    static void validateOpenForRegistration(TournamentEvent event, long currentCount) {
        if (!"PUBLISHED".equals(event.getStatus())) {
            throw new IllegalStateException("Event is not open for registration");
        }
        if (event.getRegistrationDeadline() != null
                && LocalDate.now().isAfter(event.getRegistrationDeadline())) {
            throw new IllegalStateException("Registration deadline has passed for this event");
        }
        if (event.getMaxTeams() != null && currentCount >= event.getMaxTeams()) {
            throw new IllegalStateException("Event has reached maximum team capacity");
        }
    }

    /**
     * Assert the package has the expected scope (TEAM or PLAYER) and belongs to the given event.
     */
    static void validatePackageScope(EventPackage pkg, String expectedScope, Long eventId) {
        if (!expectedScope.equals(pkg.getScope())) {
            throw new IllegalArgumentException(
                    "Selected package is not a " + expectedScope.toLowerCase() + " package");
        }
        Long pkgEventId = pkg.getEvent() != null ? pkg.getEvent().getId() : null;
        if (pkgEventId == null || !pkgEventId.equals(eventId)) {
            throw new IllegalArgumentException("Package does not belong to this event");
        }
    }
}
