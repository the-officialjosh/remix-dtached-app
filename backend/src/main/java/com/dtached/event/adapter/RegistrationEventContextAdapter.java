package com.dtached.event.adapter;

import com.dtached.model.EventDivision;
import com.dtached.model.EventPackage;
import com.dtached.model.TournamentEvent;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.registration.port.RegistrationEventContextPort;
import com.dtached.repository.EventDivisionRepository;
import com.dtached.repository.EventPackageRepository;
import com.dtached.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

/**
 * Event-module implementation of the Registration-owned
 * {@link RegistrationEventContextPort}.
 *
 * <p>This is the <strong>only</strong> class in the registration package tree
 * that may import Event-domain repositories. Everything the handlers need
 * from the Event side passes through here as plain model objects in the
 * {@link RegistrationEventContext} record.</p>
 *
 * <p>The three repositories are resolved independently so that optional ids
 * ({@code divisionId}, {@code packageId}) return {@code null} gracefully
 * rather than throwing — consistent with the "nullable division/package"
 * semantics already present in both handlers.</p>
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
                .orElseThrow(() -> new NoSuchElementException("Event not found: " + eventId));

        EventDivision division = divisionId != null
                ? divisionRepository.findById(divisionId).orElse(null)
                : null;

        EventPackage selectedPackage = packageId != null
                ? packageRepository.findById(packageId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Package not found: " + packageId))
                : null;

        return new RegistrationEventContext(event, division, selectedPackage);
    }
}
