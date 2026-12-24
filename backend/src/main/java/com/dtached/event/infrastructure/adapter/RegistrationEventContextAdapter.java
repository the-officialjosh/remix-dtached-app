package com.dtached.event.infrastructure.adapter;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Event-module implementation of the Registration-owned
 * {@link RegistrationEventContextPort}.
 *
 * <p>This is the <strong>only</strong> class in the registration package tree
 * that may import Event-domain repositories. Everything the handlers need
 * from the Event side passes through here as plain model objects in the
 * {@link RegistrationEventContext} record.</p>
 *
 * <p>Division and package are optional. A supplied division must belong to the
 * event for both new registrations and roster edits.</p>
 */
@Service
@RequiredArgsConstructor
public class RegistrationEventContextAdapter implements RegistrationEventContextPort {

    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final EventPackageRepository packageRepository;

    @Override
    @Transactional(readOnly = true)
    public RegistrationEventContext loadForRegistration(Long eventId,
                                                        Long divisionId,
                                                        Long packageId) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalStateException("Event not found"));

        EventDivision division = divisionId != null
                ? divisionRepository.findById(divisionId)
                        .filter(d -> eventId.equals(d.getEvent().getId()))
                        .orElseThrow(() -> new IllegalArgumentException("Division not found for this event"))
                : null;

        EventPackage selectedPackage = packageId != null
                ? packageRepository.findById(packageId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Package not found"))
                : null;

        return new RegistrationEventContext(event, division, selectedPackage);
    }
}
