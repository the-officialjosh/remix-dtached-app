package com.dtached.event.application.service;

import com.dtached.event.api.request.AgendaItemInput;
import com.dtached.event.api.response.AgendaItemDTO;
import com.dtached.event.domain.entity.EventScheduleItem;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.EventScheduleItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Read/replace an event's agenda items (#968). {@code replaceAgenda} is a full
 * swap — it deletes the event's existing items and inserts the supplied set —
 * so the admin editor can just POST the whole list.
 */
@Service
@RequiredArgsConstructor
public class EventAgendaService {

    private final EventRepository eventRepository;
    private final EventScheduleItemRepository agendaRepository;

    @Transactional(readOnly = true)
    public List<AgendaItemDTO> getAgenda(Long eventId) {
        requireEvent(eventId);
        return agendaRepository.findByEventIdOrderByStartTimeAscSortOrderAsc(eventId).stream()
                .map(EventAgendaService::toDTO)
                .toList();
    }

    @Transactional
    public List<AgendaItemDTO> replaceAgenda(Long eventId, List<AgendaItemInput> items) {
        TournamentEvent event = requireEvent(eventId);
        agendaRepository.deleteByEventId(eventId);
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<EventScheduleItem> toSave = new ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i++) {
            AgendaItemInput in = items.get(i);
            toSave.add(EventScheduleItem.builder()
                    .event(event)
                    .startTime(parse(in.getStartTime()))
                    .label(in.getLabel())
                    .labelFr(in.getLabelFr())
                    .location(in.getLocation())
                    .sortOrder(in.getSortOrder() != null ? in.getSortOrder() : i)
                    .build());
        }
        return agendaRepository.saveAll(toSave).stream()
                .map(EventAgendaService::toDTO)
                .toList();
    }

    private TournamentEvent requireEvent(Long eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "event_not_found"));
    }

    private static LocalDateTime parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startTime is required");
        }
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid startTime: " + raw);
        }
    }

    private static AgendaItemDTO toDTO(EventScheduleItem s) {
        return AgendaItemDTO.builder()
                .id(s.getId())
                .startTime(s.getStartTime())
                .label(s.getLabel())
                .labelFr(s.getLabelFr())
                .location(s.getLocation())
                .sortOrder(s.getSortOrder())
                .build();
    }
}
