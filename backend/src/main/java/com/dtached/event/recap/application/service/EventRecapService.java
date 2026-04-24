package com.dtached.event.recap.application.service;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.recap.domain.entity.EventRecap;
import com.dtached.event.recap.domain.entity.RecapStatus;
import com.dtached.event.recap.infrastructure.repository.EventRecapRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Draft + retrieval for {@link EventRecap} (issue #807 / G.12). Admin editor
 * and publish flow land in #808; public read endpoint in #810.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventRecapService {

    private final EventRecapRepository recapRepository;
    private final EventRepository eventRepository;
    private final RecapDraftGenerator draftGenerator;

    @Transactional(readOnly = true)
    public Optional<EventRecap> findByEvent(Long eventId) {
        return recapRepository.findByEvent_Id(eventId);
    }

    /**
     * Generate the initial draft for an event. Throws if one already exists —
     * callers fall back to {@link #findByEvent(Long)} first, then create only
     * when missing. This is intentional: we never silently overwrite edited
     * recaps.
     */
    @Transactional
    public EventRecap generateDraft(Long eventId) {
        if (recapRepository.existsByEvent_Id(eventId)) {
            throw new IllegalArgumentException("Recap already exists for event: " + eventId);
        }
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Event not found: " + eventId));
        String body = draftGenerator.generate(event);
        String title = event.getName() + " Recap";
        EventRecap recap = EventRecap.builder()
                .event(event)
                .title(title)
                .bodyMarkdown(body)
                .status(RecapStatus.DRAFT)
                .build();
        return recapRepository.save(recap);
    }
}
