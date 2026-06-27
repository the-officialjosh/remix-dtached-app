package com.dtached.event.api.controller;

import com.dtached.event.api.request.SetAgendaRequest;
import com.dtached.event.api.response.AgendaItemDTO;
import com.dtached.event.application.service.EventAgendaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin CRUD for an event's agenda (#968). The public surfaces these items via
 * {@code GET /api/public/events/{id}/schedule}; this controller is admin-only,
 * for the schedule editor.
 */
@RestController
@RequestMapping("/api/events/{eventId}/agenda")
@RequiredArgsConstructor
public class EventAgendaController {

    private final EventAgendaService eventAgendaService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AgendaItemDTO> getAgenda(@PathVariable Long eventId) {
        return eventAgendaService.getAgenda(eventId);
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AgendaItemDTO> setAgenda(@PathVariable Long eventId,
                                         @Valid @RequestBody SetAgendaRequest body) {
        return eventAgendaService.replaceAgenda(eventId, body.getItems());
    }
}
