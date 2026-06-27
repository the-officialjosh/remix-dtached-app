package com.dtached.event.application.service;

import com.dtached.event.api.request.AgendaItemInput;
import com.dtached.event.api.response.AgendaItemDTO;
import com.dtached.event.domain.entity.EventScheduleItem;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.EventScheduleItemRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventAgendaServiceTest {

    @Mock private EventRepository eventRepository;
    @Mock private EventScheduleItemRepository agendaRepository;
    @InjectMocks private EventAgendaService service;
    @Captor private ArgumentCaptor<List<EventScheduleItem>> savedCaptor;

    private final TournamentEvent event = TournamentEvent.builder().name("D7on7").build();

    @Test
    void replaceAgenda_deletesExistingThenSavesParsedItems() {
        when(eventRepository.findById(5L)).thenReturn(Optional.of(event));
        when(agendaRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        AgendaItemInput in = AgendaItemInput.builder()
                .startTime("2026-06-27T13:30").label("Lineman 1on1").labelFr("1c1 ligne").build();
        service.replaceAgenda(5L, List.of(in));

        verify(agendaRepository).deleteByEventId(5L);
        verify(agendaRepository).saveAll(savedCaptor.capture());
        List<EventScheduleItem> saved = savedCaptor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getLabel()).isEqualTo("Lineman 1on1");
        assertThat(saved.get(0).getStartTime()).isEqualTo(LocalDateTime.of(2026, 6, 27, 13, 30));
        assertThat(saved.get(0).getEvent()).isSameAs(event);
        assertThat(saved.get(0).getSortOrder()).isZero(); // index fallback when not supplied
    }

    @Test
    void replaceAgenda_emptyClearsWithoutSaving() {
        when(eventRepository.findById(5L)).thenReturn(Optional.of(event));

        List<AgendaItemDTO> result = service.replaceAgenda(5L, List.of());

        assertThat(result).isEmpty();
        verify(agendaRepository).deleteByEventId(5L);
        verify(agendaRepository, never()).saveAll(any());
    }

    @Test
    void replaceAgenda_rejectsBadStartTime() {
        when(eventRepository.findById(5L)).thenReturn(Optional.of(event));
        AgendaItemInput bad = AgendaItemInput.builder().startTime("not-a-time").label("x").build();

        assertThatThrownBy(() -> service.replaceAgenda(5L, List.of(bad)))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void getAgenda_unknownEvent404() {
        when(eventRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAgenda(9L))
                .isInstanceOf(ResponseStatusException.class);
    }
}
