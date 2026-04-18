package com.dtached.registration.application.service;
import com.dtached.registration.domain.value.RegistrationIntent;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationIntentTest {

    @Test
    void teamIntent_exposesCommonFieldsFromSealedInterface() {
        RegistrationIntent.TeamIntent team = new RegistrationIntent.TeamIntent(
                42L, 7L, 11L, 3L, List.of(101L, 102L), 0, "scouting squad");

        RegistrationIntent intent = team;

        assertEquals(42L, intent.eventId());
        assertEquals(11L, intent.packageId());
        assertEquals(3L, intent.divisionId());
        assertEquals("scouting squad", intent.notes());
    }

    @Test
    void individualIntent_exposesCommonFieldsFromSealedInterface() {
        RegistrationIntent.IndividualIntent individual = new RegistrationIntent.IndividualIntent(
                42L, 12L, 3L, "L", "M", null, "SKILLS", false, null, "solo attempt");

        RegistrationIntent intent = individual;

        assertEquals(42L, intent.eventId());
        assertEquals(12L, intent.packageId());
        assertEquals(3L, intent.divisionId());
        assertEquals("solo attempt", intent.notes());
    }

    @Test
    void sealed_switchExhaustiveOverTwoVariants() {
        RegistrationIntent team = new RegistrationIntent.TeamIntent(
                1L, 2L, 3L, 4L, List.of(), 0, null);
        RegistrationIntent indiv = new RegistrationIntent.IndividualIntent(
                1L, 2L, 3L, null, null, null, null, false, null, null);

        assertEquals("team", describe(team));
        assertEquals("individual", describe(indiv));
    }

    private String describe(RegistrationIntent intent) {
        return switch (intent) {
            case RegistrationIntent.TeamIntent t       -> "team";
            case RegistrationIntent.IndividualIntent i -> "individual";
        };
    }

    @Test
    void teamIntent_assignedPlayerIdsCannotBeNull() {
        assertThrows(NullPointerException.class, () ->
                new RegistrationIntent.TeamIntent(1L, 2L, 3L, 4L, null, 0, null));
    }
}
