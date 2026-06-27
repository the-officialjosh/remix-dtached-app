package com.dtached.event.api.request;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Full replacement set of an event's agenda items. An empty / null {@code items}
 * clears the agenda.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SetAgendaRequest {

    @Valid
    private List<AgendaItemInput> items;
}
