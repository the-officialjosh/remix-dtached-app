package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.response.EventDTO;
import com.dtached.event.api.request.CreateEventRequest;
import com.dtached.event.infrastructure.mapper.EventMapper;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.registration.infrastructure.repository.EventRegistrationPlayerRepository;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.registration.infrastructure.repository.PlayerEventRegistrationRepository;
import com.dtached.event.infrastructure.repository.*;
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
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;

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
    @Mock private PaymentRepository paymentRepository;
    @Mock private AuditService auditService;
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
        CreateEventRequest request = CreateEventRequest.builder()
                .name("New Tournament")
                .startDate(LocalDate.of(2026, 7, 15))
                .endDate(LocalDate.of(2026, 7, 16))
                .city("Laval")
                .build();

        when(eventRepository.save(any(TournamentEvent.class))).thenAnswer(inv -> {
            TournamentEvent e = inv.getArgument(0);
            e.setId(10L);
            return e;
        });
        when(eventMapper.toEventDTO(any(TournamentEvent.class))).thenReturn(
                EventDTO.builder().id(10L).name("New Tournament").city("Laval")
                        .startDate("2026-07-15").endDate("2026-07-16").build()
        );

        EventDTO result = eventService.createEvent(request);

        assertEquals("New Tournament", result.getName());
        assertEquals("Laval", result.getCity());
        verify(eventRepository).save(any(TournamentEvent.class));
    }

    @Test
    void deleteEvent_shouldCallRepository() {
        eventService.deleteEvent(1L);

        verify(eventRepository).deleteById(1L);
    }

    // ─── validateEventDates — direct unit tests (#464) ───
    // validateEventDates is package-private; tests in the same package have direct access.

    /**
     * #464: startDate after endDate must throw IllegalArgumentException.
     * Guards the guard at EventService.java:263.
     */
    @Test
    void validateEventDates_throwsWhen_startDateAfterEndDate() {
        LocalDate start = LocalDate.of(2026, 7, 20);
        LocalDate end   = LocalDate.of(2026, 7, 15);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> eventService.validateEventDates(start, end, null));
        assertTrue(ex.getMessage().contains("startDate"),
                "error message should reference startDate, got: " + ex.getMessage());
        assertTrue(ex.getMessage().contains("endDate"),
                "error message should reference endDate, got: " + ex.getMessage());
    }

    /**
     * #464: registrationDeadline after startDate must throw IllegalArgumentException.
     * Guards the guard at EventService.java:267.
     */
    @Test
    void validateEventDates_throwsWhen_registrationDeadlineAfterStartDate() {
        LocalDate start    = LocalDate.of(2026, 7, 15);
        LocalDate end      = LocalDate.of(2026, 7, 20);
        LocalDate deadline = LocalDate.of(2026, 7, 16); // after start

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> eventService.validateEventDates(start, end, deadline));
        assertTrue(ex.getMessage().contains("registrationDeadline"),
                "error message should reference registrationDeadline, got: " + ex.getMessage());
        assertTrue(ex.getMessage().contains("startDate"),
                "error message should reference startDate, got: " + ex.getMessage());
    }

    /**
     * #464: single-day event (startDate == endDate) is valid — must NOT throw.
     */
    @Test
    void validateEventDates_allowsSingleDayEvent_whenStartEqualsEnd() {
        LocalDate date = LocalDate.of(2026, 7, 15);
        assertDoesNotThrow(() -> eventService.validateEventDates(date, date, null));
    }

    /**
     * #464: registrationDeadline == startDate is valid ("same-day" cutoff) — must NOT throw.
     */
    @Test
    void validateEventDates_allowsSameDayDeadline() {
        LocalDate start    = LocalDate.of(2026, 7, 15);
        LocalDate end      = LocalDate.of(2026, 7, 20);
        LocalDate deadline = LocalDate.of(2026, 7, 15); // same as start → allowed

        assertDoesNotThrow(() -> eventService.validateEventDates(start, end, deadline));
    }

    @Test
    void deletePackage_whenRegistrationsExist_cascadesAndDeletesPackage() {
        List<Long> teamRegIds = List.of(11L, 12L, 13L);
        when(registrationRepository.findIdsBySelectedPackageId(42L)).thenReturn(teamRegIds);
        when(playerRegRepository.deleteByEventPackageId(42L)).thenReturn(2);

        eventService.deletePackage(42L);

        // Payments detached BEFORE the registrations are wiped, so the FK is safe.
        verify(paymentRepository).detachFromRegistrations(teamRegIds);
        verify(registrationRepository).deleteByIdIn(teamRegIds);
        verify(playerRegRepository).deleteByEventPackageId(42L);
        verify(packageRepository).deleteById(42L);
        verify(auditService).logAction(eq("EVENT_PACKAGES"), eq(42L), eq("DELETE"),
                any(), any(), contains("3 team registration(s), 2 player registration(s)"));
    }

    @Test
    void deletePackage_whenNoReferences_deletes() {
        when(registrationRepository.findIdsBySelectedPackageId(42L)).thenReturn(List.of());
        when(playerRegRepository.deleteByEventPackageId(42L)).thenReturn(0);

        eventService.deletePackage(42L);

        // No registrations → skip payment detach + registration delete entirely,
        // but still delete the package and audit the action.
        verify(paymentRepository, never()).detachFromRegistrations(any());
        verify(registrationRepository, never()).deleteByIdIn(any());
        verify(packageRepository).deleteById(42L);
        verify(auditService).logAction(eq("EVENT_PACKAGES"), eq(42L), eq("DELETE"),
                any(), any(), contains("0 team registration(s), 0 player registration(s)"));
    }

    @Test
    void deleteDivision_whenRegistrationsExist_throwsConflict() {
        when(registrationRepository.countByDivisionId(7L)).thenReturn(0L);
        when(playerRegRepository.countByDivisionId(7L)).thenReturn(2L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> eventService.deleteDivision(7L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(divisionRepository, never()).deleteById(any());
    }

    @Test
    void deleteDivision_whenNoReferences_deletes() {
        when(registrationRepository.countByDivisionId(7L)).thenReturn(0L);
        when(playerRegRepository.countByDivisionId(7L)).thenReturn(0L);

        eventService.deleteDivision(7L);

        verify(divisionRepository).deleteById(7L);
    }
}
