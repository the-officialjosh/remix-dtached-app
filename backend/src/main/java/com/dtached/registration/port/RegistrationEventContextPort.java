package com.dtached.registration.port;

/**
 * Registration-owned read-side port into the Event bounded context.
 *
 * <p><strong>Dependency direction:</strong> Registration defines this interface;
 * Event provides the adapter. The registration package MUST NOT import any
 * {@code com.dtached.event.infrastructure.repository.EventRepository},
 * {@code com.dtached.event.infrastructure.repository.EventDivisionRepository}, or
 * {@code com.dtached.event.infrastructure.repository.EventPackageRepository} types — all
 * Event-domain reads cross the boundary here.</p>
 *
 * <p>Enforced by ArchUnit — see {@code RegistrationEventAclTest}.</p>
 *
 * <p>This port is deliberately narrow: it answers the single question both
 * registration handlers need — "what are the Event, Division, and Package
 * for this registration intent?" — and nothing else.</p>
 */
public interface RegistrationEventContextPort {

    /**
     * Load the Event-domain context required to create or validate a registration.
     *
     * <p>The adapter resolves each id independently, tolerating {@code null}
     * {@code divisionId} and {@code packageId} (both are optional on the intent).
     * The {@code eventId} must resolve to an existing row or the adapter throws.</p>
     *
     * @param eventId    the {@code TournamentEvent.id} — must exist
     * @param divisionId the {@code EventDivision.id}, or {@code null}
     * @param packageId  the {@code EventPackage.id}, or {@code null}
     * @return hydrated {@link RegistrationEventContext}
     * @throws java.util.NoSuchElementException if the event does not exist
     */
    RegistrationEventContext loadForRegistration(Long eventId, Long divisionId, Long packageId);
}
