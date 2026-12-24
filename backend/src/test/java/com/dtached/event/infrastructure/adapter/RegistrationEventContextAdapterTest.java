package com.dtached.event.infrastructure.adapter;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.registration.port.RegistrationEventContext;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventPackageRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link RegistrationEventContextAdapter}.
 *
 * <p>Verifies that the adapter correctly resolves Event-domain ids to model objects
 * and passes them through to the returned {@link RegistrationEventContext} record,
 * including null-safe handling for optional division and package ids.</p>
 */
@ExtendWith(MockitoExtension.class)
class RegistrationEventContextAdapterTest {

    @Mock private EventRepository eventRepository;
    @Mock private EventDivisionRepository divisionRepository;
    @Mock private EventPackageRepository packageRepository;

    private RegistrationEventContextAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new RegistrationEventContextAdapter(
                eventRepository, divisionRepository, packageRepository);
    }

    // ── happy path ────────────────────────────────────────────────────────────

    @Test
    void loadForRegistration_allIdsPresent_returnsFullContext() {
        TournamentEvent event = TournamentEvent.builder().id(1L).name("Cup").build();
        EventDivision division = EventDivision.builder().event(event).id(10L).name("Open").build();
        EventPackage pkg = EventPackage.builder().id(20L).name("Standard").scope("TEAM").build();

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(divisionRepository.findById(10L)).thenReturn(Optional.of(division));
        when(packageRepository.findById(20L)).thenReturn(Optional.of(pkg));

        RegistrationEventContext ctx = adapter.loadForRegistration(1L, 10L, 20L);

        assertSame(event, ctx.event());
        assertSame(division, ctx.division());
        assertSame(pkg, ctx.selectedPackage());
    }

    @Test
    void loadForRegistration_nullDivisionId_returnNullDivision() {
        TournamentEvent event = TournamentEvent.builder().id(1L).build();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        RegistrationEventContext ctx = adapter.loadForRegistration(1L, null, null);

        assertSame(event, ctx.event());
        assertNull(ctx.division());
        assertNull(ctx.selectedPackage());
    }

    @Test
    void loadForRegistration_nullPackageId_returnsNullPackage() {
        TournamentEvent event = TournamentEvent.builder().id(1L).build();
        EventDivision division = EventDivision.builder().event(event).id(10L).build();

        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(divisionRepository.findById(10L)).thenReturn(Optional.of(division));

        RegistrationEventContext ctx = adapter.loadForRegistration(1L, 10L, null);

        assertSame(division, ctx.division());
        assertNull(ctx.selectedPackage());
    }

    @Test
    void loadForRegistration_missingDivision_doesNotSilentlyDropTheSelection() {
        TournamentEvent event = TournamentEvent.builder().id(1L).build();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(divisionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> adapter.loadForRegistration(1L, 99L, null));
    }

    @Test
    void loadForRegistration_rejectsDivisionFromAnotherEvent() {
        TournamentEvent cup = TournamentEvent.builder().id(1L).build();
        TournamentEvent camp = TournamentEvent.builder().id(2L).build();
        EventDivision division = EventDivision.builder().id(3L).event(camp).build();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(cup));
        when(divisionRepository.findById(3L)).thenReturn(Optional.of(division));

        assertThrows(IllegalArgumentException.class,
                () -> adapter.loadForRegistration(1L, 3L, null));
    }

    // ── error cases ───────────────────────────────────────────────────────────

    @Test
    void loadForRegistration_unknownEventId_throwsIllegalState() {
        when(eventRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> adapter.loadForRegistration(999L, null, null));
    }

    @Test
    void loadForRegistration_unknownPackageId_throwsIllegalArgument() {
        TournamentEvent event = TournamentEvent.builder().id(1L).build();
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(packageRepository.findById(55L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> adapter.loadForRegistration(1L, null, 55L));
    }
}
