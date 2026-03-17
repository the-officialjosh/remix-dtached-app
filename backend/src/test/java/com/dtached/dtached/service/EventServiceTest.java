package com.dtached.dtached.service;

import com.dtached.dtached.dto.EventDTO;
import com.dtached.dtached.mapper.EventMapper;
import com.dtached.dtached.model.TournamentEvent;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock private EventRepository eventRepository;
    @Mock private EventDivisionRepository divisionRepository;
    @Mock private EventRegistrationRepository registrationRepository;
    @Mock private FieldRepository fieldRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private UserRepository userRepository;
    @Mock private EventPackageRepository packageRepository;
    @Mock private PlayerEventRegistrationRepository playerRegRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private EventRegistrationPlayerRepository eventRegPlayerRepository;
    @Mock private EventMapper eventMapper;

    @InjectMocks private EventService eventService;

    private TournamentEvent buildEvent(Long id, String name, String status) {
        return TournamentEvent.builder()
                .id(id)
                .name(name)
                .status(status)
                .startDate(LocalDate.of(2026, 6, 28))
                .endDate(LocalDate.of(2026, 6, 29))
                .city("Montréal")
                .provinceState("QC")
                .format("7v7")
                .eventType("TOURNAMENT")
                .build();
    }

    private EventDTO buildEventDTO(Long id, String name, String status) {
        return EventDTO.builder()
                .id(id)
                .name(name)
                .status(status)
                .startDate("2026-06-28")
                .endDate("2026-06-29")
                .city("Montréal")
                .provinceState("QC")
                .format("7v7")
                .eventType("TOURNAMENT")
                .build();
    }

    @Test
    void getPublishedEvents_shouldReturnOnlyPublished() {
        TournamentEvent published = buildEvent(1L, "Tournoi 2026", "PUBLISHED");
        EventDTO dto = buildEventDTO(1L, "Tournoi 2026", "PUBLISHED");
        when(eventRepository.findByStatusOrderByStartDateAsc("PUBLISHED")).thenReturn(List.of(published));
        when(eventMapper.toEventDTOList(List.of(published))).thenReturn(List.of(dto));

        List<EventDTO> result = eventService.getPublishedEvents();

        assertEquals(1, result.size());
        assertEquals("Tournoi 2026", result.get(0).getName());
        assertEquals("PUBLISHED", result.get(0).getStatus());
    }

    @Test
    void getAllEvents_shouldReturnAll() {
        TournamentEvent draft = buildEvent(1L, "Draft Event", "DRAFT");
        TournamentEvent pub = buildEvent(2L, "Live Event", "PUBLISHED");
        List<TournamentEvent> events = List.of(pub, draft);
        when(eventRepository.findAllByOrderByStartDateDesc()).thenReturn(events);
        when(eventMapper.toEventDTOList(events)).thenReturn(List.of(
                buildEventDTO(2L, "Live Event", "PUBLISHED"),
                buildEventDTO(1L, "Draft Event", "DRAFT")
        ));

        List<EventDTO> result = eventService.getAllEvents();

        assertEquals(2, result.size());
    }

    @Test
    void getEvent_shouldReturnWithRelatedData() {
        TournamentEvent event = buildEvent(1L, "Test Event", "PUBLISHED");
        EventDTO dto = buildEventDTO(1L, "Test Event", "PUBLISHED");
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(eventMapper.toEventDTO(event)).thenReturn(dto);
        when(divisionRepository.findByEventId(1L)).thenReturn(List.of());
        when(eventMapper.toDivisionDTOList(List.of())).thenReturn(List.of());
        when(fieldRepository.findByEventId(1L)).thenReturn(List.of());
        when(eventMapper.toFieldDTOList(List.of())).thenReturn(List.of());
        when(registrationRepository.findByEventId(1L)).thenReturn(List.of());
        when(eventMapper.toRegistrationDTOList(List.of())).thenReturn(List.of());
        when(packageRepository.findByEventIdOrderBySortOrderAsc(1L)).thenReturn(List.of());
        when(eventMapper.toPackageDTOList(List.of())).thenReturn(List.of());
        when(playerRegRepository.findByEventId(1L)).thenReturn(List.of());
        when(eventMapper.toPlayerRegDTOList(List.of())).thenReturn(List.of());
        when(registrationRepository.countByEventId(1L)).thenReturn(0L);
        when(playerRegRepository.countByEventId(1L)).thenReturn(0L);

        Map<String, Object> result = eventService.getEvent(1L);

        assertEquals("Test Event", result.get("name"));
        assertNotNull(result.get("divisions"));
        assertNotNull(result.get("packages"));
        assertEquals(0L, result.get("registeredTeams"));
    }

    @Test
    void getEvent_shouldThrowForMissingEvent() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> eventService.getEvent(999L));
    }

    @Test
    void createEvent_shouldPersistAndReturnDTO() {
        Map<String, Object> body = Map.of(
                "name", "New Tournament",
                "startDate", "2026-07-15",
                "endDate", "2026-07-16",
                "city", "Laval"
        );

        when(eventRepository.save(any(TournamentEvent.class))).thenAnswer(inv -> {
            TournamentEvent e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });
        when(eventMapper.toEventDTO(any(TournamentEvent.class))).thenReturn(
                EventDTO.builder().id(10L).name("New Tournament").city("Laval")
                        .startDate("2026-07-15").endDate("2026-07-16").build()
        );

        EventDTO result = eventService.createEvent(body);

        assertEquals("New Tournament", result.getName());
        assertEquals("Laval", result.getCity());
        verify(eventRepository).save(any(TournamentEvent.class));
    }

    @Test
    void deleteEvent_shouldCallRepository() {
        eventService.deleteEvent(1L);

        verify(eventRepository).deleteById(1L);
    }
}
