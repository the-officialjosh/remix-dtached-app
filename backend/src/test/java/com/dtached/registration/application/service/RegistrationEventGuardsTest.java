package com.dtached.registration.application.service;

import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationEventGuardsTest {

    @Test
    void validateOpenForRegistration_acceptsPublishedBeforeDeadline() {
        TournamentEvent e = TournamentEvent.builder()
                .id(1L).status("PUBLISHED")
                .registrationDeadline(LocalDate.now().plusDays(7))
                .build();

        assertDoesNotThrow(() -> RegistrationEventGuards.validateOpenForRegistration(e, 0));
    }

    @Test
    void validateOpenForRegistration_acceptsPublishedWithNoDeadline() {
        TournamentEvent e = TournamentEvent.builder()
                .id(1L).status("PUBLISHED").build();

        assertDoesNotThrow(() -> RegistrationEventGuards.validateOpenForRegistration(e, 0));
    }

    @Test
    void validateOpenForRegistration_rejectsUnpublishedEvent() {
        TournamentEvent e = TournamentEvent.builder().id(1L).status("DRAFT").build();

        assertThrows(IllegalStateException.class,
                () -> RegistrationEventGuards.validateOpenForRegistration(e, 0));
    }

    @Test
    void validateOpenForRegistration_rejectsEventPastDeadline() {
        TournamentEvent e = TournamentEvent.builder()
                .id(1L).status("PUBLISHED")
                .registrationDeadline(LocalDate.now().minusDays(1))
                .build();

        assertThrows(IllegalStateException.class,
                () -> RegistrationEventGuards.validateOpenForRegistration(e, 0));
    }

    @Test
    void validateOpenForRegistration_rejectsWhenCapacityReached() {
        TournamentEvent e = TournamentEvent.builder()
                .id(1L).status("PUBLISHED").maxTeams(4).build();

        assertThrows(IllegalStateException.class,
                () -> RegistrationEventGuards.validateOpenForRegistration(e, 4));
        assertThrows(IllegalStateException.class,
                () -> RegistrationEventGuards.validateOpenForRegistration(e, 5));
    }

    @Test
    void validateOpenForRegistration_allowsBelowCapacity() {
        TournamentEvent e = TournamentEvent.builder()
                .id(1L).status("PUBLISHED").maxTeams(4).build();

        assertDoesNotThrow(() -> RegistrationEventGuards.validateOpenForRegistration(e, 3));
    }

    @Test
    void validatePackageScope_acceptsMatchingTeamPackage() {
        TournamentEvent event = TournamentEvent.builder().id(42L).status("PUBLISHED").build();
        EventPackage pkg = EventPackage.builder().id(7L).event(event).scope("TEAM").build();

        assertDoesNotThrow(() -> RegistrationEventGuards.validatePackageScope(pkg, "TEAM", 42L));
    }

    @Test
    void validatePackageScope_rejectsWrongScope() {
        TournamentEvent event = TournamentEvent.builder().id(42L).status("PUBLISHED").build();
        EventPackage pkg = EventPackage.builder().id(7L).event(event).scope("PLAYER").build();

        assertThrows(IllegalArgumentException.class,
                () -> RegistrationEventGuards.validatePackageScope(pkg, "TEAM", 42L));
    }

    @Test
    void validatePackageScope_rejectsPackageFromWrongEvent() {
        TournamentEvent other = TournamentEvent.builder().id(99L).build();
        EventPackage pkg = EventPackage.builder().id(7L).event(other).scope("TEAM").build();

        assertThrows(IllegalArgumentException.class,
                () -> RegistrationEventGuards.validatePackageScope(pkg, "TEAM", 42L));
    }
}
