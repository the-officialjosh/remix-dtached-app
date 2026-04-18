package com.dtached.registration.application.service;
import com.dtached.registration.domain.value.RegistrationView;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.player.domain.entity.Player;

class RegistrationViewTest {

    @Test
    void teamView_exposesCommonFieldsAndTeamKind() {
        RegistrationView.TeamView tv = new RegistrationView.TeamView(
                1L, 42L, "Summer Cup", "PENDING", "UNPAID",
                "2026-01-15T10:00:00", 7L, "Hawks", 3L, "U18", 11L, "Gold",
                false, 0, 0, null, List.of(101L, 102L));

        RegistrationView v = tv;

        assertEquals(RegistrationView.Kind.TEAM, v.kind());
        assertEquals(1L, v.id());
        assertEquals(42L, v.eventId());
        assertEquals("Summer Cup", v.eventName());
        assertEquals("PENDING", v.status());
        assertEquals("UNPAID", v.paymentStatus());
        assertEquals("2026-01-15T10:00:00", v.registeredAt());
    }

    @Test
    void individualView_exposesCommonFieldsAndIndividualKind() {
        RegistrationView.IndividualView iv = new RegistrationView.IndividualView(
                5L, 42L, "Summer Cup", "PENDING", "TEAM_MANAGED",
                "2026-01-15T10:00:00", 77L, "Jane Doe", 3L, "U18", 12L, "Player Entry",
                "L", "M", null, "SKILLS", false, null, null);

        RegistrationView v = iv;

        assertEquals(RegistrationView.Kind.INDIVIDUAL, v.kind());
        assertEquals(5L, v.id());
        assertEquals(42L, v.eventId());
    }

    @Test
    void teamAssignedView_representsPlayerAssignedToTeamRegistration() {
        RegistrationView.TeamAssignedView av = new RegistrationView.TeamAssignedView(
                17L, 42L, "Summer Cup", "ACCEPTED", "COVERED",
                "2026-01-15T10:00:00", 7L, "Hawks", 3L, "U18");

        RegistrationView v = av;

        assertEquals(RegistrationView.Kind.TEAM_ASSIGNED, v.kind());
        assertEquals(17L, v.id());
        assertEquals("Hawks", av.teamName());
    }

    @Test
    void sealed_switchExhaustiveOverAllThreeVariants() {
        RegistrationView team = new RegistrationView.TeamView(
                1L, 1L, "e", "PENDING", "UNPAID", "ts", 1L, "t", null, null, null, null,
                false, 0, 0, null, List.of());
        RegistrationView ind  = new RegistrationView.IndividualView(
                1L, 1L, "e", "PENDING", "UNPAID", "ts", 1L, "u", null, null, null, null,
                null, null, null, null, false, null, null);
        RegistrationView tag  = new RegistrationView.TeamAssignedView(
                1L, 1L, "e", "PENDING", "COVERED", "ts", 1L, "t", null, null);

        assertEquals("team", describe(team));
        assertEquals("individual", describe(ind));
        assertEquals("team-assigned", describe(tag));
    }

    private String describe(RegistrationView view) {
        return switch (view) {
            case RegistrationView.TeamView t          -> "team";
            case RegistrationView.IndividualView i    -> "individual";
            case RegistrationView.TeamAssignedView ta -> "team-assigned";
        };
    }
}
